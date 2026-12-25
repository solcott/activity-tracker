package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.produceRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.interactionErrorOf
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.interactions.CommentActions
import io.github.solcott.activitytracker.app.interactions.CommentEvent
import io.github.solcott.activitytracker.app.interactions.CommentsState
import io.github.solcott.activitytracker.app.interactions.rememberCommentCountMoved
import io.github.solcott.activitytracker.app.interactions.rememberComments
import io.github.solcott.activitytracker.app.interactions.until
import io.github.solcott.activitytracker.app.isNotFound
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.mentions.mentionScreen
import io.github.solcott.activitytracker.app.mentions.rememberMentionComposer
import io.github.solcott.activitytracker.app.mentions.stateInClub
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.report.ClubReportPlace
import io.github.solcott.activitytracker.app.report.ReportingEvent
import io.github.solcott.activitytracker.app.report.blockReported
import io.github.solcott.activitytracker.app.report.rememberReporting
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.site.SiteScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.clubs.ClubDiscussionRepository
import io.github.solcott.activitytracker.data.clubs.ClubDiscussionScopeMissingException
import io.github.solcott.activitytracker.data.clubs.ClubModerationRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.isPending
import io.github.solcott.activitytracker.data.clubs.withLikeOverrides
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.asSubject
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.moderation.ReportTarget
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ClubPinKind
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbedView
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.atgrp.ModEventView
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.uistate.circuit.produceRetainedContentState
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.flow.flow

/**
 * A club thread's page (clubs/club-discussions "The thread page"): the thread as the viewer left it (their like and comment changes laid
 * over it), then its comments with the shared comments block and field, which only members write in; the menu's Delete for its author and
 * Pin, Unpin and Mark as announcement for owners and admins, as the club (signing in as it again first when their session predates
 * discussions); and the club's thread list, which a wide window keeps beside it.
 */
@CircuitInject(ClubThreadScreen::class, SessionScope::class)
@Composable
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // Metro injects each repository; one event each.
fun ClubThreadPresenter(
    screen: ClubThreadScreen,
    navigator: Navigator,
    clubs: ClubRepository,
    discussions: ClubDiscussionRepository,
    feed: FeedRepository,
    activities: ActivityRepository,
    profiles: ProfileRepository,
    blocks: BlockRepository,
    reports: ReportRepository,
    moderation: ClubModerationRepository,
    signIn: ClubSignIn,
    clock: Clock,
): ClubThreadState {
    val uri = AtUri(screen.thread)
    val reload = rememberReload()
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    var confirmDelete by rememberRetained { mutableStateOf(false) }
    // The pin chosen while the session as the club predated discussions, made once the viewer signs in as it again.
    var pendingPin by rememberRetained { mutableStateOf<ClubThreadMenuItem?>(null) }
    val flights = rememberSingleFlight()
    val draft = rememberTextFieldState()
    val mentions = rememberMentionComposer(draft) { q -> feed.mentionSuggestions(uri, q) }
    val replyingTo = remember { mutableStateOf<CommentView?>(null) }

    val clubContent = produceRetainedContentState<ClubView?>(null, reload.key) { clubs.clubOutcome(screen.club) }
    val club = clubContent.data
    val clubDid = club?.basic?.did
    val changes by discussions.changes.collectAsState()
    val clubChanges = clubDid?.let { changes[it.value] }
    val content = produceRetainedContentState<ClubThreadView?>(null, reload.key, clubChanges) { discussions.threadOutcome(uri) }
    val loaded = content.data
    val moved = rememberCommentCountMoved(uri, loaded, feed.commentMoves)
    val likeOverrides by feed.likeOverrides.collectAsState()
    val thread =
        remember(loaded, moved, likeOverrides) {
            loaded?.withLikeOverrides(likeOverrides)?.let { view ->
                if (moved == 0) view else view.copy(replyCount = (view.replyCount + moved).coerceAtLeast(0))
            }
        }
    val threads =
        rememberRetainedPaging(
            screen.club,
            clubDid,
            reload.key,
            clubChanges,
            idOf = { view: ClubThreadView -> view.uri.value },
            enabled = clubDid != null,
        ) { cursor ->
            flow { clubDid?.let { emit(discussions.threadsPage(it, cursor)) } }
        }

    // The author's role in the club for the post card's person line, asked of the members list for them alone; a member, a reader the
    // club doesn't show its members to, or a failure shows none.
    val authorDid = loaded?.author?.did
    var authorRole by rememberRetained(clubDid, authorDid) { mutableStateOf<AppText?>(null) }
    LaunchedEffect(clubDid, authorDid, reload.key) {
        if (clubDid == null || authorDid == null) return@LaunchedEffect
        runSuspendCatching { clubs.members(clubDid, 1, listOf(authorDid)).firstOrNull() }
            .onSuccess { member -> authorRole = member?.let { ClubTexts.role(it.roles) } }
    }

    val comments = rememberComments(uri, profiles.did, reload.key, feed, openAt = screen.comment?.let(AtUri::parseOrNull))
    val actions =
        CommentActions(draft, flights, activities, blocks, comments, replyingTo, { error = it }, navigator, mentions) { by ->
            feed.commentMoves.move(uri, by)
        }
    val reporting =
        rememberReporting(
            reports,
            clubOf = { target ->
                val did = clubDid ?: return@rememberReporting null
                val name = club.basic.displayName
                when (target) {
                    is ReportTarget.ClubThread ->
                        ClubReportPlace(did, name, ClubModerationRepository.discussionSubject(did, target.uri), target.cid.value)
                    is ReportTarget.Comment ->
                        ClubReportPlace(did, name, ClubModerationRepository.discussionSubject(did, target.uri), target.cid.value)
                    else -> null
                }
            },
        ) { author, target ->
            val current = thread
            if (target is ReportTarget.Comment && current != null) {
                actions.on(CommentEvent.BlockAuthor(target.uri), current.asSubject())
            } else {
                flights.blockReported(author, blocks) { error = it }
            }
        }

    // What the club did about the viewer's own thread, and where their appeal stands (clubs/club-moderation).
    val noticeLabel = thread?.let(ClubLabels::noticeLabel)
    val clubLabel = noticeLabel?.value
    val ownThread = thread?.author?.did == profiles.did
    val appealNote = rememberTextFieldState()
    var appealing by rememberRetained { mutableStateOf(false) }
    var revealed by rememberRetained { mutableStateOf(false) }
    val appealReload = rememberReload()
    // An appeal just sent shows as waiting at once, until the host's history has it; a new label starts afresh. Once read, the history
    // alone decides, so a label the club writes again in answer (which reads as no appeal since) isn't held at Waiting.
    var appealSent by rememberRetained(clubLabel) { mutableStateOf(false) }
    // Read for the author's own thread even with no label on it, so a label the club took back on appeal still says so for a while.
    val selfHistory by
        produceRetainedState<List<ModEventView>?>(null, clubDid, clubLabel, ownThread, appealReload.key) {
            val did = clubDid
            if (did != null && ownThread) {
                runSuspendCatching { moderation.selfHistory(did, ClubModerationRepository.discussionSubject(did, uri)) }
                    .onSuccess { history ->
                        value = history
                        if (clubLabel != null && ClubModerationNotices.appealState(history) != AppealState.None) appealSent = false
                    }
            }
        }
    val readAppeal = selfHistory?.takeIf { clubLabel != null }?.let(ClubModerationNotices::appealState) ?: AppealState.None
    val appeal = if (appealSent && readAppeal == AppealState.None) AppealState.Waiting else readAppeal
    val reversal =
        selfHistory?.takeIf { clubLabel == null }?.let(ClubModerationNotices::reversal)?.takeIf { clock.now() - it.at < REVERSAL_SHOWN }

    val viewer = club?.basic?.viewer
    // A thread the AppView hasn't listed yet has no CID, so no comment, like or pin may name it until it has.
    val canInteract = viewer?.member == true && thread?.isPending != true
    val canPin = canInteract && viewer.roles.any { it == ClubRole.OWNER || it == ClubRole.ADMIN }

    fun pin(item: ClubThreadMenuItem) {
        val current = thread ?: return
        val did = clubDid ?: return
        error = null
        flights.launch(ACTING) {
            runSuspendCatching {
                when (item) {
                    ClubThreadMenuItem.Pin -> discussions.pin(did, StrongRef(current.uri, current.cid), ClubPinKind.PIN)
                    ClubThreadMenuItem.MarkAnnouncement ->
                        discussions.pin(did, StrongRef(current.uri, current.cid), ClubPinKind.ANNOUNCEMENT)
                    ClubThreadMenuItem.Unpin -> discussions.unpin(did, current.uri)
                    ClubThreadMenuItem.Delete,
                    ClubThreadMenuItem.Report -> Unit
                }
            }
                .onSuccess { pendingPin = null }
                .onFailure { e ->
                    if (e is ClubDiscussionScopeMissingException) pendingPin = item else error = uiErrorOf(UiError.Kind.PinClubThread, e)
                }
        }
    }
    val signInFlow = rememberClubSignInFlow(clubDid, signIn, flights, onSignedIn = { pendingPin?.let(::pin) }) { error = it }

    val sink: (ClubThreadEvent) -> Unit = { event ->
        when (event) {
            ClubThreadEvent.Back -> navigator.pop()
            ClubThreadEvent.Retry -> reload.retry()
            ClubThreadEvent.Like ->
                thread
                    ?.takeIf { canInteract && it.author.did != profiles.did }
                    ?.let { current ->
                        flights.launch(ClubThreadEvent.Like) {
                            runSuspendCatching { activities.toggleLike(current.asSubject()) }
                                .onFailure { e -> interactionErrorOf(e)?.let { error = it } }
                        }
                    }
            is ClubThreadEvent.Menu ->
                when (event.item) {
                    ClubThreadMenuItem.Delete -> confirmDelete = true
                    ClubThreadMenuItem.Report ->
                        thread
                            ?.takeIf { canInteract && it.author.did != profiles.did }
                            ?.let { current ->
                                reporting.eventSink(
                                    ReportingEvent.Open(
                                        ReportTarget.ClubThread(current.uri, current.cid, current.author.did),
                                        current.author.shownName,
                                    ),
                                )
                            }
                    else -> if (canPin) pin(event.item)
                }
            ClubThreadEvent.ConfirmDelete -> {
                confirmDelete = false
                thread?.let { current ->
                    error = null
                    flights.launchAction(ACTING, UiError.Kind.DeleteClubThread, onError = { error = it }) {
                        discussions.deleteThread(current)
                        navigator.pop()
                    }
                }
            }
            ClubThreadEvent.DismissDelete -> confirmDelete = false
            ClubThreadEvent.DismissError -> error = null
            ClubThreadEvent.SignInAsClub -> signInFlow.start()
            is ClubThreadEvent.OpenProfile -> navigator.goTo(ProfileScreen(event.did))
            is ClubThreadEvent.OpenMention -> mentionScreen(event.target)?.let(navigator::goTo)
            ClubThreadEvent.OpenEmbed ->
                when (val embed = thread?.embed) {
                    is ClubThreadEmbedView.Activity -> navigator.goTo(ActivityDetailScreen(embed.activity.uri.value))
                    is ClubThreadEmbedView.Segment -> navigator.goTo(SegmentScreen(embed.segment.uri.value))
                    is ClubThreadEmbedView.Site -> navigator.goTo(SiteScreen(embed.site.uri.value))
                    is ClubThreadEmbedView.DiveSite -> navigator.goTo(SiteScreen(embed.diveSite.uri.value))
                    else -> Unit
                }
            is ClubThreadEvent.OpenThread ->
                if (event.uri != screen.thread) {
                    navigator.pop()
                    navigator.goTo(ClubThreadScreen(screen.club, event.uri))
                }
            ClubThreadEvent.Appeal -> if (clubLabel != null && ownThread) appealing = true
            ClubThreadEvent.CloseAppeal -> appealing = false
            ClubThreadEvent.SendAppeal ->
                clubDid?.let { did ->
                    flights.launchAction(ClubThreadEvent.SendAppeal, UiError.Kind.SendAppeal, onError = { error = it }) {
                        moderation.appeal(did, ClubModerationRepository.discussionSubject(did, uri), appealNote.text.toString())
                        appealSent = true
                        appealing = false
                        appealNote.clearText()
                        appealReload.retry()
                    }
                }
            ClubThreadEvent.ShowHidden -> revealed = true
            ClubThreadEvent.LoadMoreThreads -> threads.loadMore()
            ClubThreadEvent.RetryThreads -> threads.retry()
        }
    }

    val page = thread?.let { current ->
        ClubThreadPage(
            thread = current,
            comments =
                CommentsState(
                    paging = comments.paging,
                    sent = comments.sent,
                    draft = draft,
                    replyingTo = replyingTo.value,
                    viewerDid = profiles.did,
                    author = current.author,
                    // Hiding comments is for an activity's owner; a thread's comments are the club's to moderate.
                    isOwn = false,
                    count = current.replyCount,
                    error = error,
                    // A non-member reads only: no field, Reply or like (clubs/club-discussions).
                    readOnly = !canInteract,
                    landOn = comments.opening.landOn,
                    notThere = comments.opening.notThere,
                    mentions = mentions.stateInClub(club?.basic?.displayName.orEmpty(), author = current.author),
                    eventSink = { e -> if (canInteract || e.isReading()) actions.on(e, current.asSubject()) },
                ),
            viewerDid = profiles.did,
            clubName = club?.basic?.displayName.orEmpty(),
            canInteract = canInteract,
            canPin = canPin,
            confirmDelete = confirmDelete,
            acting = flights.isRunning(ACTING),
            error = error,
            pinNeedsClubSignIn = pendingPin != null,
            signingInAsClub = signInFlow.signingIn,
            canReport = canInteract && !ownThread,
            notice =
                if (!ownThread) null
                else
                    noticeLabel?.let { ClubLabels.notice(it, appeal) }
                        ?: reversal?.let { r -> ModerationNotice(r.value, appeal = AppealState.Reversed) },
            appealing = appealing,
            sendingAppeal = flights.isRunning(ClubThreadEvent.SendAppeal),
            revealed = revealed,
            authorRole = authorRole,
        )
    }
    return ClubThreadState(
        club = screen.club,
        content = content.mapContent { page }.until(comments.opening),
        notFound = content.isNotFound,
        threads = threads.state,
        reporting = reporting,
        appealNote = appealNote,
        eventSink = sink,
    )
}

/** The club labels the author is told about. */

/**
 * What a non-member may still do in the comments: read them, page through them, open whom they mention, and block or mute their authors.
 */
private fun CommentEvent.isReading(): Boolean =
    when (this) {
        CommentEvent.LoadMore,
        CommentEvent.Retry,
        CommentEvent.Landed,
        is CommentEvent.LoadMoreReplies,
        is CommentEvent.BlockAuthor,
        is CommentEvent.MuteAuthor,
        is CommentEvent.OpenMention,
        is CommentEvent.Delete -> true
        else -> false
    }

/** A pin, unpin or delete in flight. */
private object ACTING

/** How long the author's notice says the club took its label back on their appeal, once the label is gone. */
private val REVERSAL_SHOWN = 7.days
