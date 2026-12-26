package io.github.solcott.activitytracker.app.inbox

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.PagedShown
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.ClubInvitesTexts
import io.github.solcott.activitytracker.app.club.ClubModerationTexts
import io.github.solcott.activitytracker.app.interactions.CommentsTexts
import io.github.solcott.activitytracker.app.invites.ActivityInvitesTexts
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.moderation.ModerationTexts
import io.github.solcott.activitytracker.app.moderation.NoticeText
import io.github.solcott.activitytracker.app.people.PeopleTexts
import io.github.solcott.activitytracker.app.people.Relationship
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.InboxCountTexts
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.clubs.ClubInvite
import io.github.solcott.activitytracker.data.clubs.ClubReportsWaiting
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.inbox.InboxHead
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ClubEventUpdate
import io.github.solcott.activitytracker.lexicon.app.InviteView
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationReason
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.hasAnswer
import io.github.solcott.uistate.hasLoaded
import io.github.solcott.uistate.isLoading
import io.github.solcott.uistate.pagedStateOf
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

// The Inbox (graph/people-inbox, graph/inbox-updates): everything someone asks of the athlete, follow requests, activity invites and club
// invites, answered as decision cards, what their clubs tell them (InboxClubs.kt), then Latest: comments, replies and mentions, and what
// others did (graph/inbox-reactions), as rows
// that open what they are about. Reached from one entry on their own profile (and, for club invites, from the Clubs tab).

/** The signed-in athlete's Inbox. */
@CircuitSerializable(SessionScope::class) data object InboxScreen : Screen

/** The athlete's follow requests: those they haven't answered and those they declined, which they can still approve. */
@Immutable
data class InboxRequests(
    val pending: ImmutableList<ProfileViewBasic> = persistentListOf(),
    val declined: ImmutableList<ProfileViewBasic> = persistentListOf(),
    /** There were more requests than were read. */
    val truncated: Boolean = false,
)

/** The athlete's activity invites: pending ones they haven't declined, and declined ones still pending, which they can still accept. */
@Immutable
data class InboxInvites(
    val pending: ImmutableList<InviteView> = persistentListOf(),
    val declined: ImmutableList<InviteView> = persistentListOf(),
)

/**
 * The athlete's club invites (clubs/club-invites): pending ones they haven't answered, and declined ones still in their inbox, which they
 * can still accept.
 */
@Immutable
data class InboxClubInvites(
    val pending: ImmutableList<ClubInvite> = persistentListOf(),
    val declined: ImmutableList<ClubInvite> = persistentListOf(),
)

@Immutable
data class InboxState(
    /** The follow requests, loaded on their own (ui/content-loading), with the answers given here laid over them. */
    val requests: ContentState<InboxRequests> = ContentState(InboxRequests()),
    /** The activity invites, loaded on their own, with the answers given anywhere laid over them. */
    val invites: ContentState<InboxInvites> = ContentState(InboxInvites()),
    /** The club invites, loaded on their own, with the answers given here laid over them. */
    val clubInvites: ContentState<InboxClubInvites> = ContentState(InboxClubInvites()),
    /** The clubs the athlete moderates with open reports (clubs/club-moderation), one card each, loaded on their own. */
    val clubReports: ContentState<ImmutableList<ClubReportsWaiting>> = ContentState(persistentListOf()),
    /**
     * What reached the athlete, newest first, a page at a time: comments, replies, mentions, likes, reposts, quotes, follows, approvals and
     * joined activities. An item's `isNew` is as the page opened, and stays so until they leave it.
     */
    val comments: PagedState<NotificationItem, InboxHead> = pagedStateOf(),
    /** What the athlete's clubs tell them (clubs/club-updates), which loads, and fails, with [comments]. */
    val yourClubs: InboxClubs = InboxClubs(),
    /** Whether this session may read [comments]: one signed in before they existed shows no section for them. */
    val listsComments: Boolean = true,
    /**
     * How many of [comments] and of [yourClubs]' updates are new, those not yet loaded included and likes and reposts left out
     * ([InboxTexts.callsForAttention]).
     */
    val new: Int = 0,
    /** There are more new ones than [new]. */
    val moreNew: Boolean = false,
    /** Signing in again would let this session list [comments], or keep what was seen for the athlete's other devices. */
    val commentsNeedSignIn: Boolean = false,
    /** Whether the athlete approves followers, so Follow requests shows even with none waiting. */
    val approvesFollowers: Boolean = false,
    /** The session can't read or write declines, so everything shows as pending and nothing can be declined until signing in again. */
    val needsSignIn: Boolean = false,
    /** Requests whose approval or decline is being written. */
    val answeringRequests: ImmutableSet<Did> = persistentSetOf(),
    /** Requests that can't be answered: their DID isn't a valid record key. */
    val unanswerable: ImmutableSet<Did> = persistentSetOf(),
    /** Invites whose decline is being written. */
    val answeringInvites: ImmutableSet<AtUri> = persistentSetOf(),
    /** The session predates clubs (spaces/client-protocol): club invites can be declined but not accepted until signing in again. */
    val clubNeedsSignIn: Boolean = false,
    /** Club invites whose answer is being written, by URI. */
    val answeringClubInvites: ImmutableSet<String> = persistentSetOf(),
    /** Why the last answer failed; loading failures are each section's own. */
    val error: UiError? = null,
    /** The signed-in athlete, whose relationship each card's badge names. */
    val viewer: Did = Did("did:plc:unknown"),
    val eventSink: (InboxEvent) -> Unit = {},
) : CircuitUiState {
    /** The requests waiting, once loaded (a typed getter, since Swift reads a content state's data erased). */
    val pendingRequests: ImmutableList<ProfileViewBasic>
        get() = requests.data.pending

    val declinedRequests: ImmutableList<ProfileViewBasic>
        get() = requests.data.declined

    val pendingInvites: ImmutableList<InviteView>
        get() = invites.data.pending

    val declinedInvites: ImmutableList<InviteView>
        get() = invites.data.declined

    val pendingClubInvites: ImmutableList<ClubInvite>
        get() = clubInvites.data.pending

    val declinedClubInvites: ImmutableList<ClubInvite>
        get() = clubInvites.data.declined

    /** The clubs with open reports, once loaded. */
    val waitingClubReports: ImmutableList<ClubReportsWaiting>
        get() = clubReports.data

    /** What of Latest has loaded so far. */
    val listedComments: List<NotificationItem>
        get() = comments.items.toList()

    /** What the page leads with: how many wait and how many are new, each left out at zero, or that nothing waits when both are. */
    val lead: InboxLead
        get() = InboxTexts.lead(waiting, new, moreNew)

    /** How many requests and invites wait for an answer, reports for review and approved clubs to be opened, among those loaded. */
    val waiting: Int
        get() =
            pendingRequests.size +
                pendingInvites.size +
                pendingClubInvites.size +
                waitingClubReports.sumOf { it.open } +
                yourClubs.approved.size

    /** How many the Declined fold holds. */
    val declinedCount: Int
        get() = declinedRequests.size + declinedInvites.size + declinedClubInvites.size

    /** Whether Follow requests shows: while the athlete approves followers, or while there are requests (or they failed to load). */
    val showsRequests: Boolean
        get() = approvesFollowers || pendingRequests.isNotEmpty() || !requests.isLoadedOrLoading

    /** Whether Activity invites shows: while there are invites, or they failed to load. */
    val showsInvites: Boolean
        get() = pendingInvites.isNotEmpty() || !invites.isLoadedOrLoading

    /** Whether Club invites shows: while there are club invites, or they failed to load. */
    val showsClubInvites: Boolean
        get() = pendingClubInvites.isNotEmpty() || !clubInvites.isLoadedOrLoading

    /** Whether Club reports shows: while a club the athlete moderates has open reports, or they failed to load. */
    val showsClubReports: Boolean
        get() = waitingClubReports.isNotEmpty() || !clubReports.isLoadedOrLoading

    /** Whether Your clubs shows: while it holds anything. Its failure is Latest's, which loads with it, and is said there. */
    val showsYourClubs: Boolean
        get() = listsComments && yourClubs.count > 0

    /** Whether the Declined fold shows: while it holds anything. */
    val showsDeclined: Boolean
        get() = declinedCount > 0

    /** Whether a card offers Decline: not while the session must sign in again. */
    val offersDecline: Boolean
        get() = !needsSignIn

    /** Whether a club invite offers Accept: not while the session predates clubs. */
    val offersClubAccept: Boolean
        get() = !clubNeedsSignIn

    /**
     * Why an answer failed, or that the session must sign in again, once over the sections; null for neither. Signing in again for the
     * account's declines or its comments comes first; for clubs alone it says why clubs need it (DESIGN.md, Notices: the most specific
     * wins).
     */
    val notice: SignInAgainNotice?
        get() =
            if (needsSignIn || commentsNeedSignIn || !clubNeedsSignIn) SignInAgainNotice.of(error, needsSignIn || commentsNeedSignIn)
            else SignInAgainNotice.of(error, needsSignIn = true, kind = UiError.Kind.ClubSignInAgain)

    /** What the requests section shows (ui/content-loading), on its own. */
    val requestsShown: ContentShown
        get() = ContentShown.of(requests, UiError.Kind.LoadFollowRequests)

    /** What the invites section shows, on its own. */
    val invitesShown: ContentShown
        get() = ContentShown.of(invites, UiError.Kind.LoadActivityInvites)

    /** What the club invites section shows, on its own. */
    val clubInvitesShown: ContentShown
        get() = ContentShown.of(clubInvites, UiError.Kind.LoadClubInvites)

    /** What the club reports section shows, on its own. */
    val clubReportsShown: ContentShown
        get() = ContentShown.of(clubReports, UiError.Kind.LoadClubReports)

    /** What shows around Latest, on its own. */
    val commentsShown: PagedShown
        get() = PagedShown.of(comments, UiError.Kind.LoadInboxComments)

    private val sectionsShown: List<ContentShown>
        get() = listOf(requestsShown, invitesShown, clubInvitesShown, clubReportsShown) + listOfNotNull(commentsAsSection)

    /** The comments as a section among the others; null while this session has none. */
    private val commentsAsSection: ContentShown?
        get() {
            val shown = commentsShown
            val first = shown.below.takeIf { shown.firstPage }
            return when {
                !listsComments -> null
                first is PagedShown.Status.Failure -> ContentShown.Failure(first.error)
                first != null -> ContentShown.Progress
                else ->
                    ContentShown.Content(
                        refreshError = (shown.above as? PagedShown.Status.Failure)?.error,
                        refreshing = shown.above is PagedShown.Status.Progress,
                    )
            }
        }

    /**
     * What the whole page shows in place of its banner and sections while no section has answered (progress) or all failed to load (one
     * failure for the page, whose Try again retries them all); null once any has loaded, when each section shows its own.
     */
    val pageShown: ContentShown?
        get() {
            val shown = sectionsShown
            return when {
                shown.all { it is ContentShown.Progress } -> ContentShown.Progress
                shown.all { it is ContentShown.Failure } -> ContentShown.Failure(ofPage((shown.first() as ContentShown.Failure).error))
                else -> null
            }
        }

    /** A refresh that failed for every section, said once over them; each section says its own otherwise ([sectionRefreshError]). */
    val pageRefreshError: UiError?
        get() {
            val errors = sectionsShown.map { (it as? ContentShown.Content)?.refreshError }
            return errors.first()?.takeIf { errors.all { error -> error != null } }?.let(::ofPage)
        }

    /** A section's [error] as the page's own, since it names no one section when all of them failed. */
    private fun ofPage(error: UiError) = error.copy(kind = UiError.Kind.LoadInbox)

    /** [shown]'s refresh failure, when it's that section's alone. */
    fun sectionRefreshError(shown: ContentShown): UiError? =
        (shown as? ContentShown.Content)?.refreshError.takeIf { pageRefreshError == null }

    /** The comments' refresh failure, when it's theirs alone. */
    val commentsRefreshError: UiError?
        get() = commentsAsSection?.let(::sectionRefreshError)

    /** Whether a refresh is under way over what's listed. */
    val isRefreshing: Boolean
        get() =
            pageShown == null &&
                (requests.isReloading || invites.isReloading || clubInvites.isReloading || clubReports.isReloading || comments.isRefreshing)

    /** [account]'s relationship badge on its card (the Inbox isn't sectioned by relationship), from the served viewer state. */
    fun badge(account: ProfileViewBasic): AppText? = PeopleTexts.badge(Relationship.of(account, viewer))

    /** Whether [account]'s request can be answered now: not while its answer is written, nor when it can't be answered at all. */
    fun canAnswer(account: ProfileViewBasic): Boolean = account.did !in answeringRequests && account.did !in unanswerable

    /** Whether [invite]'s answers can be used now: not while its decline is written. */
    fun canAnswer(invite: InviteView): Boolean = invite.uri !in answeringInvites

    /** Whether [invite]'s answers can be used now: not while one is written. */
    fun canAnswer(invite: ClubInvite): Boolean = invite.uri !in answeringClubInvites
}

/** Whether a section that has loaded is loading again. */
private val ContentState<*>.isReloading: Boolean
    get() = hasLoaded && isLoading

/** Whether what's listed is loading again. */
private val PagedState<*, *>.isRefreshing: Boolean
    get() = hasAnswer && refresh is LoadStatus.Loading

/** What the Inbox leads with (DESIGN.md, Decisions lead): its [figures] side by side, read aloud as one phrase, [spoken]. */
@Immutable data class InboxLead(val figures: ImmutableList<InboxFigure>, val spoken: AppText)

/** One of the lead's figures: [number], set larger than its [label]; the label alone, "Nothing waiting", with no number. */
@Immutable data class InboxFigure(val number: AppText?, val label: AppText)

/** How a long section of cards folds (graph/people-inbox), so the comments under them stay within reach. */
object InboxFold {
    /** How many cards a folded section shows. */
    const val SHOWN: Int = 3

    /** How many of a section's [count] cards show, [open] once the athlete asked for them all. */
    fun shown(count: Int, open: Boolean): Int = if (open) count else count.coerceAtMost(SHOWN)

    /** Whether a section of [count] cards offers to show them all. */
    fun offersAll(count: Int, open: Boolean): Boolean = !open && count > SHOWN
}

/** Whether a section has loaded, or is still loading for the first time, rather than failed with nothing loaded (which it shows). */
private val ContentState<*>.isLoadedOrLoading: Boolean
    get() = hasLoaded || errorOrNull == null

/** A discussion's line on its row ([InboxTexts.threadLine]): "In Saturday's route", and "Lone Peak Riders · 1 hour ago". */
@Immutable data class InboxThreadLine(val thread: AppText, val clubAndTime: AppText)

/** What the Inbox says, chosen here for the shared and the native UI (dev/shared-display-text). */
@Suppress("TooManyFunctions") // One per thing the page says, so both UIs ask the same.
object InboxTexts {
    val title: AppText = AppText.named("inbox_title")

    /** The lead: "3 waiting" and "2 new", each left out at zero, or "Nothing waiting" with neither. */
    fun lead(waiting: Int, new: Int, moreNew: Boolean): InboxLead {
        val figures = buildList {
            if (waiting > 0) add(InboxFigure(AppText.whole(waiting), AppText.Plural("inbox_waiting_label", waiting)))
            if (new > 0) add(InboxFigure(InboxCountTexts.number(new, moreNew), AppText.Plural("inbox_new_label", new)))
        }
        val spoken =
            AppText.joined(
                listOfNotNull(
                    AppText.countOrNull("inbox_waiting", waiting),
                    AppText.Plural("inbox_new", new, persistentListOf(InboxCountTexts.number(new, moreNew))).takeIf { new > 0 },
                ),
            )
        val nothing = AppText.named("inbox_nothing_waiting")
        return InboxLead(figures.ifEmpty { listOf(InboxFigure(null, nothing)) }.toImmutableList(), spoken ?: nothing)
    }

    /** Shows all of a folded section's cards: "Show all 8". */
    fun showAll(count: Int): AppText = AppText.named("inbox_show_all", AppText.whole(count))

    /** Latest, the section of what reached the athlete, last on the page. */
    val comments: AppText = AppText.named("inbox_comments")

    /** What that section says while nothing has reached the athlete. */
    val noComments: AppText = AppText.named("inbox_comments_none")

    /** Who wrote it or did it last, as [why] names them, which a row sets in semibold. */
    fun writer(item: NotificationItem): AppText = LabelText.shownName(author(item))

    /** Whom [item]'s row shows: the latest of the people who did it, or whose words it holds, its comment's writer or its text's. */
    fun author(item: NotificationItem): ProfileViewBasic =
        requireNotNull(item.people?.accounts?.firstOrNull() ?: item.comment?.author ?: item.text?.author)

    /**
     * What [item] is listed by, each once: its comment's address, or that of the record its text is in; for what people did, with the
     * reason, since one post is both liked and reposted, and for a joined activity with who joined it, since each has a row.
     */
    fun id(item: NotificationItem): String =
        when {
            item.people == null -> about(item)
            item.reason == NotificationReason.JOIN -> "${item.reason} ${about(item)} ${author(item).did.value}"
            else -> "${item.reason} ${about(item)}"
        }

    /** The address of the comment or the record [item] is about. */
    private fun about(item: NotificationItem): String =
        item.comment?.uri?.value
            ?: when (val on = item.subject) {
                is NotificationSubject.Activity -> on.uri.value
                is NotificationSubject.Post -> on.uri.value
                is NotificationSubject.Discussion -> on.uri.value
                is NotificationSubject.Report -> on.uri.value
                is NotificationSubject.Profile -> on.account.did.value
                is NotificationSubject.Club -> on.club.value
                is NotificationSubject.Unknown -> "${author(item).did.value} ${item.at}"
            }

    /**
     * Why [item] is listed: "Carol mentioned you", "Bob and 6 others liked your activity", "Fay followed you"; a reason of a newer app
     * reads as "Carol commented".
     */
    fun why(item: NotificationItem): AppText =
        when (item.reason) {
            NotificationReason.LIKE -> reacted("inbox_liked_${liked(item)}", item)
            NotificationReason.REPOST -> reacted("inbox_reposted_post", item)
            NotificationReason.MENTION -> AppText.named("inbox_mentioned", writer(item))
            NotificationReason.REPLY -> AppText.named("inbox_replied", writer(item))
            NotificationReason.QUOTE -> AppText.named("inbox_quoted", writer(item))
            NotificationReason.FOLLOW -> AppText.named("inbox_followed", writer(item))
            NotificationReason.APPROVAL -> AppText.named("inbox_approved", writer(item))
            NotificationReason.JOIN -> AppText.named("inbox_joined", writer(item))
            else -> AppText.named("inbox_commented", writer(item))
        }

    /** The string [name] for one person, or its plural for the latest of them "and 6 others"; "499+" when not all were counted. */
    private fun reacted(name: String, item: NotificationItem): AppText {
        val others = (item.people?.count ?: 1) - 1
        val said = AppText.whole(others).let { if (item.people?.more == true) AppText.named("inbox_more_than", it) else it }
        return if (others < 1) AppText.named(name, writer(item))
        else AppText.Plural("${name}_others", others, persistentListOf(writer(item), said))
    }

    /** What of the athlete's was liked, as its strings name it. */
    private fun liked(item: NotificationItem): String =
        when {
            item.comment != null -> "comment"
            item.subject is NotificationSubject.Activity -> "activity"
            item.subject is NotificationSubject.Post -> "post"
            item.subject is NotificationSubject.Discussion -> "thread"
            else -> "something"
        }

    /** Whether [item], when new, counts as new in the lead and on You: likes and reposts only carry the dot (graph/inbox-reactions). */
    fun callsForAttention(item: NotificationItem): Boolean =
        item.reason != NotificationReason.LIKE && item.reason != NotificationReason.REPOST

    /**
     * [item]'s words with its mentions, coloured and never links, since the whole row opens where they are: a comment's from its start, any
     * other text's from shortly before the [viewer]'s own name.
     */
    fun words(item: NotificationItem, viewer: Did): MentionText =
        item.text?.let { MentionText.of(it.text, it.facets).around(viewer.value) }
            ?: MentionText.of(item.comment?.text.orEmpty(), item.comment?.facets)

    /** What [item]'s labels and its writer's call for, said over its words as on the Comments screen. */
    fun notices(item: NotificationItem): ImmutableList<NoticeText> =
        ModerationTexts.notices(moderation(item), isOwn = false).toImmutableList()

    /**
     * What the labels on [item]'s record, whichever text it is, and on its writer call for; for what people did, those on the one named
     * alone, since a liked comment is the athlete's own.
     */
    fun moderation(item: NotificationItem): ModerationDecision {
        val onWords = if (item.people == null) item.comment?.labels ?: item.text?.labels else null
        return ModerationDecision.of(onWords, author(item).labels, isOwn = false)
    }

    /**
     * Where [item] was written: "On your Ridge loop", "On Dan's post", "On Saturday's route" for a comment on a thread, whose club follows
     * ([club]), or for a text of its writer's own, "In Carol's Tuesday lap", "In a report on Wiggly Woods", "In Saturday's route"; null for
     * a place of a newer app. What people did to something of the athlete's own names it alone ("Ridge loop"), and null where [why] has
     * said it all: a post, a quote, a follow or an approval.
     */
    fun place(item: NotificationItem, viewer: Did): AppText? =
        if (item.reason == NotificationReason.QUOTE || item.people != null && item.comment == null) named(item.subject)
        else written(item, viewer)

    /** What [on] is called, for a row that has said whose it is; null for what has no name of its own there. */
    private fun named(on: NotificationSubject): AppText? =
        when (on) {
            is NotificationSubject.Activity -> title(on)
            is NotificationSubject.Discussion -> on.title?.let(AppText::written) ?: AppText.named("inbox_in_a_thread")
            else -> null
        }

    private fun title(on: NotificationSubject.Activity): AppText =
        on.title?.let(AppText::written) ?: LabelText.activityType(ActivityType(on.sport, on.subSport))

    private fun written(item: NotificationItem, viewer: Did): AppText? =
        when (val on = item.subject) {
            is NotificationSubject.Activity -> {
                val title = title(on)
                if (item.text != null) AppText.named("inbox_in_theirs", LabelText.shownName(on.author), title)
                else if (on.author.did == viewer) AppText.named("inbox_on_yours", title)
                else AppText.named("inbox_on_theirs", LabelText.shownName(on.author), title)
            }
            is NotificationSubject.Post ->
                if (item.text != null) AppText.named("inbox_in_their_post", LabelText.shownName(on.author))
                else if (on.author.did == viewer) AppText.named("inbox_on_your_post")
                else AppText.named("inbox_on_their_post", LabelText.shownName(on.author))
            is NotificationSubject.Discussion ->
                on.title?.let { AppText.named(if (item.text != null) "inbox_in_thread" else "inbox_on_thread", AppText.written(it)) }
                    ?: AppText.named("inbox_in_a_thread")
            is NotificationSubject.Club -> AppText.named("inbox_in_club_description")
            is NotificationSubject.Report ->
                on.placeName?.let { AppText.named("inbox_in_report", AppText.written(it)) } ?: AppText.named("inbox_in_unnamed_report")
            is NotificationSubject.Profile -> AppText.named("inbox_in_their_bio", LabelText.shownName(on.account))
            is NotificationSubject.Unknown -> null
        }

    /** The club whose discussion [item] was written in; null anywhere else. */
    fun club(item: NotificationItem): AppText? = (item.subject as? NotificationSubject.Discussion)?.let { LabelText.name(it.clubName) }

    /** Whether [item] is a club's own words, so its picture is the club's square one. */
    fun isClubs(item: NotificationItem): Boolean = item.subject is NotificationSubject.Club

    /** When [item] was said or done: when its comment was written, or for anything else, when it took its place here. */
    private fun posted(item: NotificationItem, now: Instant, zone: TimeZone): AppText =
        CommentsTexts.posted(item.comment?.createdAt?.takeIf { item.people == null } ?: item.at, now, zone)

    /** The muted line under the words: "On your Ridge loop · 5 minutes ago", "In Saturday's route · Lone Peak Riders · 1 hour ago". */
    fun line(item: NotificationItem, viewer: Did, now: Instant, zone: TimeZone): AppText {
        val posted = posted(item, now, zone)
        return AppText.dotted(listOfNotNull(place(item, viewer), club(item), posted)) ?: posted
    }

    /**
     * A discussion's [line] in the two parts that fare differently when it's too long: the thread, which is cut, and the club with the
     * time, which never are and go under it where they leave it too little room. Null for any other place, whose line wraps as it is.
     */
    fun threadLine(item: NotificationItem, viewer: Did, now: Instant, zone: TimeZone): InboxThreadLine? {
        val club = club(item)
        val thread = place(item, viewer)
        return if (club == null || thread == null) null else InboxThreadLine(thread, AppText.dotted(club, posted(item, now, zone)))
    }

    /** What the whole row reads as: "New. Carol mentioned you, See you there, On Dan's Ridge loop, 20 minutes ago". */
    fun spoken(item: NotificationItem, viewer: Did, now: Instant, zone: TimeZone): AppText {
        val why = why(item).let { if (item.isNew == true) AppText.named("inbox_new_row", it) else it }
        val rest =
            notices(item).map { it.text } +
                listOfNotNull(
                    words(item, viewer).text.takeIf { it.isNotBlank() }?.let(AppText::written),
                    place(item, viewer),
                    club(item),
                    posted(item, now, zone),
                )
        return AppText.joined(listOf(why) + rest) ?: why
    }

    /** Whether [item]'s row opens anything: not when it's on something this app doesn't know. */
    fun opens(item: NotificationItem): Boolean = item.subject !is NotificationSubject.Unknown

    val requests: AppText = AppText.named("inbox_follow_requests")

    val invites: AppText = AppText.named("inbox_activity_invites")

    /** The Declined fold, with how many it holds. */
    fun declined(count: Int): AppText = AppText.named("inbox_declined", AppText.whole(count))

    /** What a request asks. */
    val wantsToFollow: AppText = AppText.named("inbox_wants_to_follow")

    val clubInvitesTitle: AppText = AppText.named("inbox_club_invites")

    /** What a club invite asks: that it invites the athlete to join. Its message, if any, follows ([clubInviteMessage]). */
    val clubInviteAsks: AppText = AppText.named("inbox_club_invites_you")

    /** The message the club wrote with [invite], under what it asks; null when it wrote none. */
    fun clubInviteMessage(invite: ClubInvite): AppText? = ClubInvitesTexts.message(invite)

    /** When [invite] lapses, in [zone]; null for one that doesn't. */
    fun clubInviteExpiry(invite: ClubInvite, zone: TimeZone): AppText? = ClubInvitesTexts.expiry(invite, zone)

    val accept: AppText = AppText.named("club_invite_accept")

    val clubReportsTitle: AppText = ClubModerationTexts.inboxSection

    /** A club's card: "3 reports to review". */
    fun clubReports(waiting: ClubReportsWaiting): AppText = ClubModerationTexts.toReview(waiting.open)

    /** The club's name on its card, or "Unknown account" before its row is known. */
    fun clubName(waiting: ClubReportsWaiting): AppText = waiting.view?.displayName?.let(AppText::written) ?: LabelText.unknownAccount

    val review: AppText = ClubModerationTexts.review

    val declinedClubInvitesNote: AppText = AppText.named("inbox_club_invites_declined_help")

    /** Follow requests' empty line, while the athlete approves followers and none wait. */
    val noRequests: AppText = AppText.named("follow_requests_none")

    /** That only the first requests were read. */
    val truncated: AppText = AppText.named("follow_requests_truncated")

    /** The Declined fold's notes: that only the athlete sees whom they declined, and that a declined invite can still be accepted. */
    val declinedRequestsNote: AppText = AppText.named("follow_requests_declined_help")

    val declinedInvitesNote: AppText = AppText.named("activity_invites_declined_help")

    val approve: AppText = AppText.named("follow_requests_approve")

    val decline: AppText = AppText.named("follow_requests_decline")

    val view: AppText = AppText.named("activity_invites_view")

    /** The invite's activity by its title, or by its type when it has none. */
    fun inviteTitle(invite: InviteView): AppText = ActivityInvitesTexts.title(invite)

    /** The activity's distance in [units] and its time, or its time alone when it has no distance. */
    fun inviteSummary(invite: InviteView, units: UnitSystem): AppText = ActivityInvitesTexts.summary(invite, units)
}

sealed interface InboxEvent {
    data object Back : InboxEvent

    /** Approves [did]'s request, waiting or declined. */
    data class Approve(val did: Did) : InboxEvent

    /** Declines [did]'s request, privately. */
    data class DeclineRequest(val did: Did) : InboxEvent

    /** Opens Join activity for [invite]. */
    data class View(val invite: AtUri) : InboxEvent

    /** Declines [invite], privately. */
    data class DeclineInvite(val invite: AtUri) : InboxEvent

    /** Opens [did]'s profile. */
    data class OpenProfile(val did: Did) : InboxEvent

    /** Joins [uri]'s club with the invite, waiting or declined, then opens the club. */
    data class AcceptClubInvite(val uri: String) : InboxEvent

    /** Declines the club invite [uri], on this account. */
    data class DeclineClubInvite(val uri: String) : InboxEvent

    /** Opens [did]'s club page, to read it before answering. */
    data class OpenClub(val did: Did) : InboxEvent

    /** Opens [did]'s review of its open reports (clubs/club-moderation). */
    data class ReviewClub(val did: Did) : InboxEvent

    /** Loads the club reports again after they failed. */
    data object RetryClubReports : InboxEvent

    /** Loads the club invites again after they failed. */
    data object RetryClubInvites : InboxEvent

    /** Opens what [item] is about: its comment where it was written, scrolled to it, or its subject's page. */
    data class OpenComment(val item: NotificationItem) : InboxEvent

    /** Opens [did]'s club, which approved the athlete's request: opening it finishes joining, so its card goes. */
    data class OpenApprovedClub(val did: Did) : InboxEvent

    /** Opens the event [update] is about, of several dates the soonest. */
    data class OpenEvent(val update: ClubEventUpdate) : InboxEvent

    /** Loads the next page of comments. */
    data object LoadMoreComments : InboxEvent

    /** Loads the comments, or their next page, again after they failed. */
    data object RetryComments : InboxEvent

    /** Loads every section again, asked for or after all failed. */
    data object Retry : InboxEvent

    /** Loads the requests again after they failed. */
    data object RetryRequests : InboxEvent

    /** Loads the invites again after they failed. */
    data object RetryInvites : InboxEvent

    /** Signs out, so the athlete can sign in again with what this session lacks ([InboxState.notice]). */
    data object SignInAgain : InboxEvent
}
