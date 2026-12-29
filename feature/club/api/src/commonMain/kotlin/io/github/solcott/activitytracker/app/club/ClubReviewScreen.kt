package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.clubs.ReviewAnswer
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.atproto.LabelValue
import io.github.solcott.dataresult.Origin
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.hasLoaded
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * A club's review (clubs/club-moderation): its open reports one at a time, oldest first, each answered Keep, Hide or Take down (or the
 * member removed or banned), or skipped; answering moves straight to the next, and after the last the page says All reviewed. For a club's
 * owners, admins and moderators, as the club through their session as it. [club] is its DID or handle; [subject], when set, is opened first
 * (a wide window's side pane picks one).
 */
@CircuitSerializable(SessionScope::class) data class ClubReviewScreen(val club: String, val subject: String? = null) : Screen

/** What kind of thing a report is about. */
enum class ReviewSubjectKind {
    Thread,
    Comment,
    Event,
    Member,

    /** A record of a kind the app doesn't draw. */
    Other,
}

/** One open report in the queue, as the side pane lists it: what it's about, its leading reason and how many reported it. */
@Immutable
data class OpenReport(
    /** The subject at the club's host: a record's space URI, or an account's DID. */
    val subject: String,
    val kind: ReviewSubjectKind,
    /** When it was first reported. */
    val firstReportedAt: Instant,
    val reportCount: Int,
    /** Whose it is, when the host says. */
    val author: String? = null,
)

/** The reported thing as it shows in the club. */
@Immutable
sealed interface ReviewSubject {
    /** A thread: its author line, title and text. */
    @Immutable data class Thread(val author: ProfileViewBasic?, val title: String, val text: String?) : ReviewSubject

    /** A comment, with its thread's title when it's known. */
    @Immutable data class Comment(val author: ProfileViewBasic?, val text: String, val threadTitle: String?) : ReviewSubject

    /** An event's card body. */
    @Immutable data class Event(val name: String, val startsAt: Instant?, val place: String?) : ReviewSubject

    /** A member's person row. */
    @Immutable data class Member(val actor: ProfileViewBasic?, val did: String) : ReviewSubject

    /** Gone from the host, or of a kind the app doesn't draw. */
    @Immutable data class Unavailable(val kind: ReviewSubjectKind) : ReviewSubject
}

/** One reason the subject was reported for, with how many reported it so ([ClubModerationTexts.reason]). */
@Immutable data class ReviewReason(val reasonType: String, val count: Int)

/** A reporter's note, as they wrote it. */
@Immutable data class ReviewNote(val text: String, val at: Instant)

/**
 * The author's appeal of the club's last answer, with their [note] when they wrote one, and the club's [label] it appeals (`!takedown` or
 * `!hide`) while that label is live, which Reverse takes back.
 */
@Immutable data class ReviewAppeal(val at: Instant, val note: String? = null, val label: String? = null)

/** How an earlier report on the same subject was answered. */
enum class ReviewOutcome {
    Kept,
    Hidden,
    TakenDown,
    Removed,
    Banned,

    /** The club's label taken back on its author's appeal. */
    Reversed,

    /** Resolved some other way (another client, or by hand at the host). */
    Resolved,
}

/** One earlier answer in the subject's history, with how many reports it answered. */
@Immutable data class ReviewHistoryEntry(val outcome: ReviewOutcome, val reports: Int, val at: Instant)

/** Everything the review shows about the current report. */
@Immutable
data class ReviewDetail(
    val subject: ReviewSubject,
    /** Most reported first. */
    val reasons: ImmutableList<ReviewReason> = persistentListOf(),
    /** Oldest first. */
    val notes: ImmutableList<ReviewNote> = persistentListOf(),
    /** Earlier answers, newest first. */
    val history: ImmutableList<ReviewHistoryEntry> = persistentListOf(),
    /** The rule reporters cited most, by title, when any did. */
    val citedRule: String? = null,
    /** The author's appeal, when it's why the subject is open again. */
    val appeal: ReviewAppeal? = null,
    /**
     * The reason a Hide or Take down writes on its label: the one most reporters gave, or, for a subject an appeal reopened with no new
     * reports, the one the reports the club last answered gave; null when none was named.
     */
    val labelReasonType: String? = null,
    /** The [OpenReport.subject] this detail was read for, so an answer never takes another report's reason. */
    val reportSubject: String? = null,
)

/** The confirmation an answer asks for before it's sent: Take down with the rule broken, Reverse, Remove member or Ban member. */
@Immutable
data class ReviewConfirm(
    val answer: ReviewAnswer,
    /** For Take down: the chosen rule's URI; null until one is chosen (a take down may also cite none). */
    val rule: String? = null,
) {
    /** Whether its Confirm is drawn as destructive: every answer but Reverse, which gives back what the club took away. */
    val destructive: Boolean
        get() = answer != ReviewAnswer.REVERSE
}

@Immutable
data class ClubReviewState(
    val club: String,
    /** The club's name for the muted line, once known. */
    val clubName: String? = null,
    /** The open reports as they stood when the review opened, oldest first (ui/content-loading). */
    val queue: ContentState<ImmutableList<OpenReport>> = ContentState(persistentListOf()),
    /** Where the review is in [reports]; at their end, it's done. */
    val index: Int = 0,
    /** The current report's subject, reasons, notes and history, loaded on their own. */
    val detail: ContentState<ReviewDetail?> = ContentState(null),
    /** The club's rules, which Take down names. */
    val rules: ImmutableList<ClubRuleView> = persistentListOf(),
    /** The confirmation up, or null. */
    val confirming: ReviewConfirm? = null,
    /** Whether the reporters' notes sheet is up. */
    val notesOpen: Boolean = false,
    /** Whether the history strip is open in place. */
    val historyOpen: Boolean = false,
    /** Whether an answer is on its way. */
    val answering: Boolean = false,
    /** How many reports were answered in this pass, and how many skipped, for the done page. */
    val answered: Int = 0,
    val skipped: Int = 0,
    /** The subjects answered in this pass, which the side pane marks and no longer counts. */
    val answeredSubjects: ImmutableList<String> = persistentListOf(),
    /** Whether this account holds a session as the club; without it the page offers to sign in as the club. */
    val canReview: Boolean = true,
    /** Whether a sign-in as the club is waiting on the browser. */
    val signingIn: Boolean = false,
    /** Why the last answer failed, until dismissed; loading failures are [queue]'s and [detail]'s own. */
    val error: UiError? = null,
    val eventSink: (ClubReviewEvent) -> Unit = {},
) : CircuitUiState {
    /**
     * [queue] as the page draws it: without a session as the club there is no queue to wait for, so the page shows, with its sign-in
     * notice.
     */
    val shownQueue: ContentState<ImmutableList<OpenReport>>
        get() = if (canReview || queue.hasLoaded) queue else ContentState(persistentListOf(), Origin.Network, LoadStatus.Idle)

    /** The open reports, typed for Swift. */
    val reports: ImmutableList<OpenReport>
        get() = queue.data

    /** The report under review, or null once done or before the queue loads. */
    val current: OpenReport?
        get() = reports.getOrNull(index)

    /** The current report's details, typed for Swift. */
    val shownDetail: ReviewDetail?
        get() = detail.data

    /** Whose the report under review is, by name: the member's or the author's shown name, else "Unknown account", never a DID. */
    val subjectName: AppText
        get() =
            when (val subject = shownDetail?.subject) {
                is ReviewSubject.Member -> subject.actor?.let(LabelText::shownName)
                is ReviewSubject.Thread -> subject.author?.let(LabelText::shownName)
                is ReviewSubject.Comment -> subject.author?.let(LabelText::shownName)
                else -> null
            } ?: LabelText.unknownAccount

    /** The confirmation's title, naming [subjectName]; null with no confirmation up or no report under review. */
    val confirmTitle: AppText?
        get() {
            val confirm = confirming ?: return null
            val report = current ?: return null
            return ClubModerationTexts.confirmTitle(confirm, report.kind, subjectName)
        }

    /** Every report was answered or skipped (or there were none): the page says All reviewed. */
    val done: Boolean
        get() = queue.hasLoaded && index >= reports.size

    /** What the page shows in place of its body while the queue loads or fails; null once it has loaded. */
    val queueShown: ContentShown
        get() = ContentShown.of(shownQueue, UiError.Kind.LoadClubReports)

    /** What the report's body shows while its details load or fail. */
    val detailShown: ContentShown
        get() = ContentShown.of(detail, UiError.Kind.LoadClubReports)

    /** "1 of 3" in the bar, or null when done. */
    val position: AppText?
        get() = if (done || reports.isEmpty()) null else ClubModerationTexts.position(index + 1, reports.size)

    /**
     * Whether the page offers Skip and the answer bar: a report is shown and the athlete may review it as the club, so not while it asks
     * them to sign in as the club first.
     */
    val offersAnswers: Boolean
        get() = current != null && canReview && !done

    /** The answer bar can be used: a report is shown and nothing is on its way. */
    val canAnswer: Boolean
        get() = canReview && current != null && detail.data != null && !answering

    /** Whether the ⋯ menu offers Remove member and Ban member: the report is about someone in the club. */
    val offersMemberActions: Boolean
        get() = current?.let { it.author != null || it.kind == ReviewSubjectKind.Member } == true

    /** Whether Hide and Take down are offered: a member is answered only with Keep, Remove or Ban. */
    val offersLabels: Boolean
        get() = current?.kind != ReviewSubjectKind.Member

    /** The club's live label its author appealed, when their appeal is why the report is open: Reverse takes it back. */
    val appealedLabel: String?
        get() = shownDetail?.appeal?.label

    /** Whether the bar offers Reverse: the author appealed a label the club still has on it. */
    val offersReverse: Boolean
        get() = appealedLabel != null

    /** Keep's label in the bar: "Keep", or what it keeps on an appeal ("Keep the takedown", "Keep it hidden"). */
    val keepText: AppText
        get() = ClubModerationTexts.keep(appealedLabel)

    /**
     * Whether the ⋯ menu offers [answer], asked per answer (in [ReviewAnswer]'s order) since a list of enums can't reach Swift: on an
     * appeal, the label the club doesn't already have on it (the bar holds Reverse and Keep), then Remove member and Ban member for a
     * report about someone in the club.
     */
    fun inMenu(answer: ReviewAnswer): Boolean =
        when (answer) {
            ReviewAnswer.HIDE -> offersLabels && appealedLabel == LabelValue.TAKEDOWN
            ReviewAnswer.TAKE_DOWN -> offersLabels && appealedLabel == LabelValue.HIDE
            ReviewAnswer.REMOVE,
            ReviewAnswer.BAN -> offersMemberActions
            ReviewAnswer.KEEP,
            ReviewAnswer.REVERSE -> false
        }

    /** Whether the bar shows the ⋯ menu at all. */
    val offersMenu: Boolean
        get() = ReviewAnswer.entries.any(::inMenu)

    /** Whether [answer] is drawn as destructive in the menu: every one but Hide, which only collapses what it answers. */
    fun isDestructive(answer: ReviewAnswer): Boolean = answer != ReviewAnswer.HIDE

    /** Whether [rule] is the one chosen in the Take down confirmation, asked per rule from Swift. */
    fun isChosenRule(rule: ClubRuleView): Boolean = confirming?.rule == rule.uri

    /** Whether [report] is the one under review, for the side pane's selection. */
    fun isCurrent(report: OpenReport): Boolean = report.subject == current?.subject

    /** Whether [report] was answered in this pass: the side pane marks it Answered. */
    fun isAnswered(report: OpenReport): Boolean = report.subject in answeredSubjects

    /** How many reports are still waiting: the side pane's heading. */
    val waitingCount: Int
        get() = reports.count { it.subject !in answeredSubjects }

    /** What the side pane says under [report]'s kind: how many reported it, or that it was answered. */
    fun paneLine(report: OpenReport): AppText =
        if (isAnswered(report)) ClubModerationTexts.answeredRow else ClubModerationTexts.reportCount(report.reportCount)
}

sealed interface ClubReviewEvent {
    data object Back : ClubReviewEvent

    /** Keep and Hide answer at once; Take down, Reverse, Remove and Ban open their confirmation. */
    data class Answer(val answer: ReviewAnswer) : ClubReviewEvent

    /** Picks the rule a Take down names, or none. */
    data class PickRule(val rule: String?) : ClubReviewEvent

    /** Sends the answer the confirmation asks about. */
    data object Confirm : ClubReviewEvent

    data object CancelConfirm : ClubReviewEvent

    /** Moves on without answering: the report comes round again next time. */
    data object Skip : ClubReviewEvent

    /** Opens [subject] from the side pane, answered or not. */
    data class Select(val subject: String) : ClubReviewEvent

    data object ToggleHistory : ClubReviewEvent

    data object ShowNotes : ClubReviewEvent

    data object HideNotes : ClubReviewEvent

    /** Loads again whatever failed to load: the queue or the report. */
    data object Retry : ClubReviewEvent

    data object SignInAsClub : ClubReviewEvent

    data object DismissError : ClubReviewEvent
}
