package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.report.ReportTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.DurationText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.data.clubs.ReviewAnswer
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.LabelView
import io.github.solcott.activitytracker.lexicon.atproto.LabelValue
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

/** Where an appeal of the club's action stands, as its author sees it. */
enum class AppealState {
    /** Not appealed: Appeal is offered. */
    None,

    /** Appealed, not yet answered. */
    Waiting,

    /** The club kept its action after the appeal. */
    Upheld,

    /** The club took its action back. */
    Reversed,
}

/**
 * What the author of something the club hid or took down sees on it (clubs/club-moderation): which [value] (`!takedown` or `!hide`), the
 * reason the reporters gave ([reasonType], a `ModReasonType` value) and the rule the moderator named, as the club's label says them, and
 * where an appeal stands.
 */
@Immutable
data class ModerationNotice(
    val value: String,
    val rule: String? = null,
    val appeal: AppealState = AppealState.None,
    val reasonType: String? = null,
) {
    val takenDown: Boolean
        get() = value == LabelValue.TAKEDOWN

    /** Whether Appeal is offered. */
    val offersAppeal: Boolean
        get() = appeal == AppealState.None
}

/** How a thread shows inside its club (clubs/club-moderation). */
enum class ClubThreadShown {
    Whole,

    /** The club took it down: members see "Taken down by …" in its place; its author still sees it whole, with the notice. */
    TakenDown,

    /** The club hid it: collapsed behind "Hidden by the club's moderators · Show". */
    Hidden,
}

/** The club's own labels on what's said inside it, read the one way both UIs and the presenters do. */
object ClubLabels {
    /** The club's `!takedown` or `!hide` on [thread], whichever it wrote, or null. */
    fun noticeValue(thread: ClubThreadView): String? = noticeLabel(thread)?.value

    /** The club's `!takedown` or `!hide` label on [thread], with why when the club said, or null. */
    fun noticeLabel(thread: ClubThreadView): LabelView? =
        thread.labels?.firstOrNull { it.src == thread.club && (it.value == LabelValue.TAKEDOWN || it.value == LabelValue.HIDE) }

    /** The notice [thread]'s author sees, from the club's label on it, with [appeal]; null when the club hasn't hidden or taken it down. */
    fun notice(thread: ClubThreadView, appeal: AppealState): ModerationNotice? = noticeLabel(thread)?.let { notice(it, appeal) }

    /** The notice the club's [label] gives its record's author, with [appeal]. */
    fun notice(label: LabelView, appeal: AppealState): ModerationNotice =
        ModerationNotice(label.value, rule = label.reason?.rule, appeal = appeal, reasonType = label.reason?.reasonType)

    /** How [thread] shows to [viewer]: its author sees their own whole, with the notice over it. */
    fun shown(thread: ClubThreadView, viewer: String): ClubThreadShown =
        when {
            thread.author.did.value == viewer -> ClubThreadShown.Whole
            else ->
                when (noticeValue(thread)) {
                    LabelValue.TAKEDOWN -> ClubThreadShown.TakenDown
                    LabelValue.HIDE -> ClubThreadShown.Hidden
                    else -> ClubThreadShown.Whole
                }
        }
}

/** What club moderation says, chosen here for the shared and the native UI (dev/shared-display-text). */
@Suppress("TooManyFunctions") // One per thing the review, the banner, the notice and the rules sheet say, so both UIs ask the same.
object ClubModerationTexts {
    /** The waiting banner and the Inbox card: "3 reports to review". */
    fun toReview(count: Int): AppText = AppText.count("club_reports_to_review", count)

    /** The banner's lead numeral, set larger than its label; the banner reads as [toReview] aloud. */
    fun toReviewNumber(count: Int): AppText = AppText.whole(count)

    /** What follows the numeral: "reports to review". */
    fun toReviewLabel(count: Int): AppText = AppText.Plural("club_reports_to_review_label", count)

    val review: AppText = AppText.named("club_review")

    val reviewTitle: AppText = AppText.named("club_review_title")

    /** The Inbox's section title. */
    val inboxSection: AppText = AppText.named("club_reports_section")

    /** "1 of 3". */
    fun position(number: Int, total: Int): AppText = AppText.named("club_review_position", AppText.whole(number), AppText.whole(total))

    /** "Reported in Lone Peak Riders · first 40 min ago", or "first reported 40 min ago" before the club's name is known. */
    fun reportedIn(clubName: String?, firstReportedAt: Instant, now: Instant): AppText {
        val ago = DurationText.approximate(now - firstReportedAt)
        return if (clubName == null) AppText.named("club_review_first_reported", ago)
        else AppText.named("club_review_reported_in", AppText.written(clubName), ago)
    }

    /** "Appealed by its author 5 min ago": why a subject the club answered is open again. */
    fun appealed(appeal: ReviewAppeal, now: Instant): AppText =
        AppText.named("club_review_appealed", DurationText.approximate(now - appeal.at))

    /** The author's appeal note, quoted, or null without one. */
    fun appealQuote(appeal: ReviewAppeal): AppText? = appeal.note?.let(::quoted)

    /** A reporter's or author's note as they wrote it, in quotation marks. */
    fun quoted(note: String): AppText = AppText.named("club_review_quoted_note", AppText.written(note))

    /** A reason's label: the known reasons by name, anything else as Other. */
    fun reason(reasonType: String): AppText = ReportTexts.clubReason(reasonType)

    /** A side pane row's line once its report was answered in this pass. */
    val answeredRow: AppText = AppText.named("club_review_answered_row")

    /** A reason's count: "2 reports". */
    fun reportCount(count: Int): AppText = AppText.count("club_report_count", count)

    /** The reasons as one phrase read aloud: "Harassment, 2 reports; off topic, 1 report". */
    fun reasonsSpoken(reasons: List<ReviewReason>): AppText? =
        reasons
            .map { AppText.named("club_review_reason_spoken", reason(it.reasonType), reportCount(it.count)) }
            .reduceOrNull { list, next -> AppText.named("club_review_reasons_joined", list, next) }

    /** The notes strip: "Notes from reporters (2)". */
    fun notes(count: Int): AppText = AppText.named("club_review_notes", AppText.whole(count))

    /** The rule reporters cited: "Cites: No selling". */
    fun cited(rule: String): AppText = AppText.named("club_review_cited", AppText.written(rule))

    /** The history strip, closed: "Earlier: 1 report kept · Nov 30", from the newest earlier answer, in [zone]. */
    fun historySummary(history: List<ReviewHistoryEntry>, zone: TimeZone): AppText? {
        val latest = history.firstOrNull() ?: return null
        return AppText.named("club_review_earlier", historyLine(latest, zone))
    }

    /** One earlier answer: "1 report kept · Nov 30". */
    fun historyLine(entry: ReviewHistoryEntry, zone: TimeZone): AppText {
        val date = entry.at.toLocalDateTime(zone).date
        return AppText.dotted(AppText.count(outcomeName(entry.outcome), entry.reports), DateText.monthDay(date.month.number, date.day))
    }

    private fun outcomeName(outcome: ReviewOutcome): String =
        when (outcome) {
            ReviewOutcome.Kept -> "club_review_outcome_kept"
            ReviewOutcome.Hidden -> "club_review_outcome_hidden"
            ReviewOutcome.TakenDown -> "club_review_outcome_taken_down"
            ReviewOutcome.Removed -> "club_review_outcome_removed"
            ReviewOutcome.Banned -> "club_review_outcome_banned"
            ReviewOutcome.Reversed -> "club_review_outcome_reversed"
            ReviewOutcome.Resolved -> "club_review_outcome_resolved"
        }

    /** An answer's label in the bar or its menu. */
    fun answer(answer: ReviewAnswer): AppText =
        AppText.named(
            when (answer) {
                ReviewAnswer.KEEP -> "club_review_keep"
                ReviewAnswer.HIDE -> "club_review_hide"
                ReviewAnswer.TAKE_DOWN -> "club_review_take_down"
                ReviewAnswer.REMOVE -> "club_review_remove"
                ReviewAnswer.BAN -> "club_review_ban"
                ReviewAnswer.REVERSE -> "club_review_reverse"
            },
        )

    /** Keep in the bar: "Keep", or on an appeal of [appealedLabel], what keeping it means ("Keep the takedown", "Keep it hidden"). */
    fun keep(appealedLabel: String?): AppText =
        when (appealedLabel) {
            null -> answer(ReviewAnswer.KEEP)
            LabelValue.TAKEDOWN -> AppText.named("club_review_keep_takedown")
            else -> AppText.named("club_review_keep_hidden")
        }

    val skip: AppText = AppText.named("club_review_skip")

    val more: AppText = AppText.named("club_review_more")

    /** The confirmation's title: "Take down this thread?", "Remove Jo from the club?", "Ban Jo?". */
    fun confirmTitle(confirm: ReviewConfirm, kind: ReviewSubjectKind, name: String): AppText =
        confirmTitle(confirm, kind, AppText.written(name))

    /** [confirmTitle] with the [name] as the shared rules give it ([ClubReviewState.subjectName]). */
    fun confirmTitle(confirm: ReviewConfirm, kind: ReviewSubjectKind, name: AppText): AppText =
        when (confirm.answer) {
            ReviewAnswer.REMOVE -> AppText.named("club_review_confirm_remove", name)
            ReviewAnswer.BAN -> AppText.named("club_review_confirm_ban", name)
            ReviewAnswer.REVERSE -> AppText.named("club_review_confirm_reverse", subjectName(kind))
            else -> AppText.named("club_review_confirm_take_down", subjectName(kind))
        }

    /** What the confirmation says happens, naming the [rule] a take down cites. */
    fun confirmMessage(confirm: ReviewConfirm, rule: String?): AppText =
        when (confirm.answer) {
            ReviewAnswer.REMOVE -> AppText.named("club_review_confirm_remove_message")
            ReviewAnswer.BAN -> AppText.named("club_review_confirm_ban_message")
            ReviewAnswer.REVERSE -> AppText.named("club_review_confirm_reverse_message")
            else ->
                if (rule == null) AppText.named("club_review_confirm_take_down_message")
                else AppText.named("club_review_confirm_take_down_rule", AppText.written(rule))
        }

    /** The Take down confirmation's rule prompt and its no-rule choice. */
    val whichRule: AppText = AppText.named("club_review_which_rule")

    val noRule: AppText = AppText.named("club_review_no_rule")

    /** A rule in a list: "2. No selling". */
    fun numberedRule(number: Int, title: String): AppText =
        AppText.named("club_rule_numbered", AppText.whole(number), AppText.written(title))

    /** The subject named in a sentence: "this thread", "this comment", "this event". */
    fun subjectName(kind: ReviewSubjectKind): AppText =
        AppText.named(
            when (kind) {
                ReviewSubjectKind.Thread -> "club_review_this_thread"
                ReviewSubjectKind.Comment -> "club_review_this_comment"
                ReviewSubjectKind.Event -> "club_review_this_event"
                ReviewSubjectKind.Member -> "club_review_this_member"
                ReviewSubjectKind.Other -> "club_review_this_post"
            },
        )

    /** A subject that's gone or that the app doesn't draw. */
    /** What a report is about, as a list row names it: "Thread", "Member". */
    fun kindLabel(kind: ReviewSubjectKind): AppText =
        AppText.named(
            when (kind) {
                ReviewSubjectKind.Thread -> "club_review_kind_thread"
                ReviewSubjectKind.Comment -> "club_review_kind_comment"
                ReviewSubjectKind.Event -> "club_review_kind_event"
                ReviewSubjectKind.Member -> "club_review_kind_member"
                ReviewSubjectKind.Other -> "club_review_kind_post"
            },
        )

    fun unavailable(kind: ReviewSubjectKind): AppText = AppText.named("club_review_unavailable", subjectName(kind))

    val allReviewed: AppText = AppText.named("club_review_all_reviewed")

    /** An account under review that has no profile here and no verified handle, named so rather than by its DID. */
    val unknownAccount: AppText = AppText.named("club_review_unknown_account")

    /** Under All reviewed: "3 answered · 1 skipped", or "3 answered". */
    fun doneSummary(answered: Int, skipped: Int): AppText =
        if (skipped == 0) AppText.count("club_review_answered", answered)
        else AppText.dotted(AppText.count("club_review_answered", answered), AppText.count("club_review_skipped", skipped))

    /** The confirmation's Confirm button, named for its answer. */
    fun confirmButton(answer: ReviewAnswer): AppText = answer(answer)

    // What members and the author see.

    /** In a taken-down thread's place: "Taken down by Lone Peak Riders". */
    fun takenDownBy(clubName: String): AppText = AppText.named("club_taken_down_by", AppText.written(clubName))

    /** Over a hidden thread or comment: "Hidden by the club's moderators". */
    val hidden: AppText = AppText.named("club_hidden")

    val show: AppText = AppText.named("club_hidden_show")

    /** The author's notice title: "Your thread was taken down", "Your thread is hidden", or "Your thread is back" once reversed. */
    fun noticeTitle(notice: ModerationNotice): AppText =
        AppText.named(
            when {
                notice.appeal == AppealState.Reversed -> "club_notice_reversed"
                notice.takenDown -> "club_notice_taken_down"
                else -> "club_notice_hidden"
            },
        )

    /**
     * What the notice says: the reason reporters gave and the rule the moderator named, when the club's label says them, then that only
     * they still see it (taken down) or that members see it collapsed (hidden).
     */
    fun noticeBody(notice: ModerationNotice): AppText {
        if (notice.appeal == AppealState.Reversed) return AppText.named("club_notice_reversed_effect")
        val effect = AppText.named(if (notice.takenDown) "club_notice_taken_down_effect" else "club_notice_hidden_effect")
        val ruled = notice.rule?.let { AppText.named("club_notice_rule", AppText.written(it), effect) } ?: effect
        return notice.reasonType?.let { AppText.named("club_notice_reason", ReportTexts.clubReason(it), ruled) } ?: ruled
    }

    /** Where the appeal stands, or null before one is sent. */
    fun appealState(state: AppealState): AppText? =
        when (state) {
            AppealState.None -> null
            AppealState.Waiting -> AppText.named("club_appeal_waiting")
            AppealState.Upheld -> AppText.named("club_appeal_upheld")
            AppealState.Reversed -> AppText.named("club_appeal_reversed")
        }

    val appeal: AppText = AppText.named("club_appeal")

    val appealTitle: AppText = AppText.named("club_appeal_title")

    val appealNote: AppText = AppText.named("club_appeal_note")

    val appealSend: AppText = AppText.named("club_appeal_send")

    // Joining.

    /** The rules sheet on joining. */
    val rulesTitle: AppText = AppText.named("club_rules_sheet_title")

    fun rulesIntro(clubName: String): AppText = AppText.named("club_rules_sheet_intro", AppText.written(clubName))

    val agreeAndJoin: AppText = AppText.named("club_rules_agree_join")

    val agreeAndRequest: AppText = AppText.named("club_rules_agree_request")

    /** What a banned athlete sees in place of Join. */
    val banned: AppText = AppText.named("club_banned_note")

    /** Marks a join request from someone the club banned: a state, so a status badge beside their name, never a role's quiet badge. */
    val bannedBadge: StatusMark = StatusMark(AppText.named("club_banned_badge"), StatusKind.Banned)
}
