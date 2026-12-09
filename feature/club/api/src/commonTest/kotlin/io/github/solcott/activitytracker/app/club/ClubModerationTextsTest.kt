package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.DurationText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.data.clubs.ReviewAnswer
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ClubLabelReason
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.LabelView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.atgrp.ModReasonType
import io.github.solcott.activitytracker.lexicon.atproto.LabelValue
import io.github.solcott.dataresult.Origin
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.TimeZone

/** What club moderation says (clubs/club-moderation, dev/shared-display-text), and the review state's derived getters. */
class ClubModerationTextsTest {
    private val club = Did("did:plc:lonepeak")
    private val dave = Did("did:plc:dave")
    private val now = Instant.parse("2026-12-05T18:00:00Z")
    private val discussion = "at:space/${club.value}/app.activitytracker.space.clubDiscussion/self"

    @Test
    fun countsArePluralsOfTheirNumber() {
        assertEquals(AppText.Plural("club_reports_to_review", 3, persistentListOf(AppText.whole(3))), ClubModerationTexts.toReview(3))
        assertEquals(AppText.whole(3), ClubModerationTexts.toReviewNumber(3))
        assertEquals(AppText.Plural("club_reports_to_review_label", 1), ClubModerationTexts.toReviewLabel(1))
        assertEquals(AppText.count("club_report_count", 2), ClubModerationTexts.reportCount(2))
        assertEquals(AppText.named("club_review_position", AppText.whole(1), AppText.whole(3)), ClubModerationTexts.position(1, 3))
        assertEquals(AppText.named("club_review_notes", AppText.whole(2)), ClubModerationTexts.notes(2))
    }

    @Test
    fun eachKnownReasonHasItsNameAndAnyOtherReadsAsOther() {
        val names =
            mapOf(
                ModReasonType.SPAM to "club_reason_spam",
                ModReasonType.VIOLATION to "club_reason_violation",
                ModReasonType.MISLEADING to "club_reason_misleading",
                ModReasonType.NSFW to "club_reason_nsfw",
                ModReasonType.RUDE to "club_reason_rude",
                ModReasonType.OTHER to "club_reason_other",
            )
        names.forEach { (type, name) -> assertEquals(AppText.named(name), ClubModerationTexts.reason(type), type) }
        assertEquals(AppText.named("club_reason_other"), ClubModerationTexts.reason("org.example.defs#reasonWhatever"))
        assertEquals(AppText.named("club_reason_other"), ClubModerationTexts.reason(""))
    }

    @Test
    fun theReasonsReadAloudAsOnePhrase() {
        assertNull(ClubModerationTexts.reasonsSpoken(emptyList()))
        val one = AppText.named("club_review_reason_spoken", AppText.named("club_reason_rude"), AppText.count("club_report_count", 2))
        assertEquals(one, ClubModerationTexts.reasonsSpoken(listOf(ReviewReason(ModReasonType.RUDE, 2))))
        val two = AppText.named("club_review_reason_spoken", AppText.named("club_reason_spam"), AppText.count("club_report_count", 1))
        assertEquals(
            AppText.named("club_review_reasons_joined", one, two),
            ClubModerationTexts.reasonsSpoken(listOf(ReviewReason(ModReasonType.RUDE, 2), ReviewReason(ModReasonType.SPAM, 1))),
        )
    }

    @Test
    fun reportedInNamesTheClubOnceKnown() {
        val ago = AppText.count("duration_minutes", 40)
        assertEquals(AppText.named("club_review_first_reported", ago), ClubModerationTexts.reportedIn(null, now - 40.minutes, now))
        assertEquals(
            AppText.named("club_review_reported_in", AppText.written("Lone Peak Riders"), ago),
            ClubModerationTexts.reportedIn("Lone Peak Riders", now - 40.minutes, now),
        )
    }

    @Test
    fun theHistoryLineCountsReportsAnsweredAndTheSummaryShowsTheNewest() {
        val zone = TimeZone.UTC
        val kept = ReviewHistoryEntry(ReviewOutcome.Kept, reports = 1, at = Instant.parse("2026-11-30T12:00:00Z"))
        val hidden = ReviewHistoryEntry(ReviewOutcome.Hidden, reports = 2, at = Instant.parse("2026-11-20T12:00:00Z"))
        val keptLine = AppText.named("club_review_history_line", AppText.count("club_review_outcome_kept", 1), DateText.monthDay(11, 30))
        assertEquals(keptLine, ClubModerationTexts.historyLine(kept, zone))
        assertEquals(
            AppText.named("club_review_history_line", AppText.count("club_review_outcome_hidden", 2), DateText.monthDay(11, 20)),
            ClubModerationTexts.historyLine(hidden, zone),
        )
        assertEquals(AppText.named("club_review_earlier", keptLine), ClubModerationTexts.historySummary(listOf(kept, hidden), zone))
        assertNull(ClubModerationTexts.historySummary(emptyList(), zone))
        val outcomes =
            mapOf(
                ReviewOutcome.TakenDown to "club_review_outcome_taken_down",
                ReviewOutcome.Removed to "club_review_outcome_removed",
                ReviewOutcome.Banned to "club_review_outcome_banned",
                ReviewOutcome.Reversed to "club_review_outcome_reversed",
                ReviewOutcome.Resolved to "club_review_outcome_resolved",
            )
        outcomes.forEach { (outcome, name) ->
            val line = ClubModerationTexts.historyLine(kept.copy(outcome = outcome), zone)
            assertEquals(AppText.named("club_review_history_line", AppText.count(name, 1), DateText.monthDay(11, 30)), line)
        }
    }

    @Test
    fun theHistoryDateIsTheDayInTheViewersZone() {
        val lateEvening = ReviewHistoryEntry(ReviewOutcome.Kept, 1, Instant.parse("2026-12-01T03:00:00Z"))
        val line = ClubModerationTexts.historyLine(lateEvening, TimeZone.of("America/Denver"))
        assertEquals(
            AppText.named("club_review_history_line", AppText.count("club_review_outcome_kept", 1), DateText.monthDay(11, 30)),
            line,
        )
    }

    @Test
    fun confirmationsNameWhatTheyDoAndTheRuleATakeDownCites() {
        val takeDown = ReviewConfirm(ReviewAnswer.TAKE_DOWN, rule = "at:space/x/r2")
        assertEquals(
            AppText.named("club_review_confirm_take_down", AppText.named("club_review_this_thread")),
            ClubModerationTexts.confirmTitle(takeDown, ReviewSubjectKind.Thread, "Dave"),
        )
        assertEquals(
            AppText.named("club_review_confirm_take_down", AppText.named("club_review_this_comment")),
            ClubModerationTexts.confirmTitle(takeDown, ReviewSubjectKind.Comment, "Dave"),
        )
        assertEquals(
            AppText.named("club_review_confirm_take_down_rule", AppText.written("No selling")),
            ClubModerationTexts.confirmMessage(takeDown, "No selling"),
        )
        assertEquals(AppText.named("club_review_confirm_take_down_message"), ClubModerationTexts.confirmMessage(takeDown, null))

        val remove = ReviewConfirm(ReviewAnswer.REMOVE)
        assertEquals(
            AppText.named("club_review_confirm_remove", AppText.written("Dave")),
            ClubModerationTexts.confirmTitle(remove, ReviewSubjectKind.Member, "Dave"),
        )
        assertEquals(AppText.named("club_review_confirm_remove_message"), ClubModerationTexts.confirmMessage(remove, "No selling"))

        val ban = ReviewConfirm(ReviewAnswer.BAN)
        assertEquals(
            AppText.named("club_review_confirm_ban", AppText.written("Dave")),
            ClubModerationTexts.confirmTitle(ban, ReviewSubjectKind.Thread, "Dave"),
        )
        assertEquals(AppText.named("club_review_confirm_ban_message"), ClubModerationTexts.confirmMessage(ban, null))
        assertEquals(AppText.named("club_review_ban"), ClubModerationTexts.confirmButton(ReviewAnswer.BAN))
    }

    @Test
    fun eachAnswerAndSubjectHasItsOwnName() {
        assertEquals(ReviewAnswer.entries.size, ReviewAnswer.entries.map(ClubModerationTexts::answer).distinct().size)
        assertEquals(ReviewSubjectKind.entries.size, ReviewSubjectKind.entries.map(ClubModerationTexts::subjectName).distinct().size)
        assertEquals(
            AppText.named("club_review_unavailable", AppText.named("club_review_this_event")),
            ClubModerationTexts.unavailable(ReviewSubjectKind.Event),
        )
    }

    @Test
    fun theDoneSummaryLeavesOutSkippedWhenNoneWere() {
        assertEquals(AppText.count("club_review_answered", 3), ClubModerationTexts.doneSummary(3, 0))
        assertEquals(
            AppText.named(
                "club_review_answered_skipped",
                AppText.count("club_review_answered", 3),
                AppText.count("club_review_skipped", 1),
            ),
            ClubModerationTexts.doneSummary(3, 1),
        )
    }

    @Test
    fun theNoticeSaysWhatHappenedAndNamesTheRuleWhenThereIsOne() {
        val takenDown = ModerationNotice(LabelValue.TAKEDOWN, rule = "No selling")
        assertTrue(takenDown.takenDown)
        assertEquals(AppText.named("club_notice_taken_down"), ClubModerationTexts.noticeTitle(takenDown))
        assertEquals(
            AppText.named("club_notice_rule", AppText.written("No selling"), AppText.named("club_notice_taken_down_effect")),
            ClubModerationTexts.noticeBody(takenDown),
        )
        assertEquals(AppText.named("club_notice_taken_down_effect"), ClubModerationTexts.noticeBody(takenDown.copy(rule = null)))

        assertEquals(
            AppText.named(
                "club_notice_reason",
                ClubModerationTexts.reason(ModReasonType.VIOLATION),
                AppText.named("club_notice_rule", AppText.written("No selling"), AppText.named("club_notice_taken_down_effect")),
            ),
            ClubModerationTexts.noticeBody(takenDown.copy(reasonType = ModReasonType.VIOLATION)),
            "the reason reporters gave leads",
        )

        val hidden = ModerationNotice(LabelValue.HIDE)
        assertFalse(hidden.takenDown)
        assertEquals(AppText.named("club_notice_hidden"), ClubModerationTexts.noticeTitle(hidden))
        assertEquals(AppText.named("club_notice_hidden_effect"), ClubModerationTexts.noticeBody(hidden))
    }

    @Test
    fun aReversedNoticeSaysTheThreadIsBack() {
        val reversed = ModerationNotice(LabelValue.TAKEDOWN, rule = "No selling", appeal = AppealState.Reversed)
        assertEquals(AppText.named("club_notice_reversed"), ClubModerationTexts.noticeTitle(reversed))
        assertEquals(AppText.named("club_notice_reversed_effect"), ClubModerationTexts.noticeBody(reversed))
    }

    @Test
    fun keepNamesWhatItKeepsOnAnAppealAndReverseConfirmsWithoutRed() {
        assertEquals(AppText.named("club_review_keep"), ClubModerationTexts.keep(null))
        assertEquals(AppText.named("club_review_keep_takedown"), ClubModerationTexts.keep(LabelValue.TAKEDOWN))
        assertEquals(AppText.named("club_review_keep_hidden"), ClubModerationTexts.keep(LabelValue.HIDE))
        assertEquals(AppText.named("club_review_reverse"), ClubModerationTexts.answer(ReviewAnswer.REVERSE))
        val reverse = ReviewConfirm(ReviewAnswer.REVERSE)
        assertFalse(reverse.destructive)
        assertTrue(ReviewConfirm(ReviewAnswer.BAN).destructive)
        assertEquals(
            AppText.named("club_review_confirm_reverse", AppText.named("club_review_this_thread")),
            ClubModerationTexts.confirmTitle(reverse, ReviewSubjectKind.Thread, "Dave"),
        )
        assertEquals(AppText.named("club_review_confirm_reverse_message"), ClubModerationTexts.confirmMessage(reverse, null))
    }

    @Test
    fun appealIsOfferedOnlyBeforeOneIsSentAndEachStateSaysWhereItStands() {
        assertTrue(ModerationNotice(LabelValue.TAKEDOWN).offersAppeal)
        assertNull(ClubModerationTexts.appealState(AppealState.None))
        mapOf(
                AppealState.Waiting to "club_appeal_waiting",
                AppealState.Upheld to "club_appeal_upheld",
                AppealState.Reversed to "club_appeal_reversed",
            )
            .forEach { (state, name) ->
                assertEquals(AppText.named(name), ClubModerationTexts.appealState(state))
                assertFalse(ModerationNotice(LabelValue.TAKEDOWN, appeal = state).offersAppeal, "$state")
            }
    }

    private fun thread(author: Did = dave, vararg labels: LabelView) =
        ClubThreadView(
            uri = AtUri.of(author, "app.activitytracker.club.thread", "3ksell"),
            cid = Cid("bafythread"),
            club = club,
            author = ProfileViewBasic(did = author, handle = Handle("dave.test"), displayName = "Dave"),
            title = "Selling my Stumpjumper",
            createdAt = now,
            indexedAt = now,
            lastActivity = now,
            labels = labels.toList().ifEmpty { null },
        )

    @Test
    fun aThreadShowsWholeUntilTheClubLabelsItAndAlwaysToItsAuthor() {
        assertEquals(ClubThreadShown.Whole, ClubLabels.shown(thread(), "did:plc:alice"))
        assertNull(ClubLabels.noticeValue(thread()))

        val takenDown = thread(dave, LabelView(club, value = LabelValue.TAKEDOWN))
        assertEquals(ClubThreadShown.TakenDown, ClubLabels.shown(takenDown, "did:plc:alice"))
        assertEquals(ClubThreadShown.Whole, ClubLabels.shown(takenDown, dave.value), "its author sees it whole")
        assertEquals(LabelValue.TAKEDOWN, ClubLabels.noticeValue(takenDown))

        val hidden = thread(dave, LabelView(club, value = LabelValue.HIDE))
        assertEquals(ClubThreadShown.Hidden, ClubLabels.shown(hidden, "did:plc:alice"))
        assertEquals(ClubThreadShown.Whole, ClubLabels.shown(hidden, dave.value))
    }

    @Test
    fun theNoticeReadsWhyFromTheClubsLabel() {
        assertNull(ClubLabels.notice(thread(), AppealState.None))
        val reason = ClubLabelReason(ModReasonType.SPAM, rule = "No selling")
        val notice = ClubLabels.notice(thread(dave, LabelView(club, value = LabelValue.TAKEDOWN, reason = reason)), AppealState.Waiting)
        assertEquals(ModerationNotice(LabelValue.TAKEDOWN, "No selling", AppealState.Waiting, ModReasonType.SPAM), notice)
        assertEquals(
            ModerationNotice(LabelValue.HIDE),
            ClubLabels.notice(thread(dave, LabelView(club, value = LabelValue.HIDE)), AppealState.None),
            "a label written before reasons were carries none",
        )
    }

    @Test
    fun anAppealSaysWhenAndQuotesItsNote() {
        val appeal = ReviewAppeal(now - 5.minutes, "Not spam")
        assertEquals(AppText.named("club_review_appealed", DurationText.approximate(5.minutes)), ClubModerationTexts.appealed(appeal, now))
        assertEquals(AppText.named("club_review_quoted_note", AppText.written("Not spam")), ClubModerationTexts.appealQuote(appeal))
        assertNull(ClubModerationTexts.appealQuote(appeal.copy(note = null)))
    }

    @Test
    fun theSidePaneMarksWhatThisPassAnsweredAndCountsTheRest() {
        val state = review(1).copy(answeredSubjects = persistentListOf(reports[0].subject))
        assertTrue(state.isAnswered(reports[0]))
        assertFalse(state.isAnswered(reports[1]))
        assertEquals(2, state.waitingCount)
        assertEquals(3, review(0).waitingCount)
        assertEquals(ClubModerationTexts.answeredRow, state.paneLine(reports[0]))
        assertEquals(ClubModerationTexts.reportCount(2), state.paneLine(reports[1]))
    }

    @Test
    fun onlyTheClubsOwnTakedownOrHideCounts() {
        val elsewhere = thread(dave, LabelView(Did("did:plc:otherclub"), value = LabelValue.TAKEDOWN))
        assertEquals(ClubThreadShown.Whole, ClubLabels.shown(elsewhere, "did:plc:alice"))
        val custom = thread(dave, LabelView(club, value = "spoiler"))
        assertNull(ClubLabels.noticeValue(custom))
        assertEquals(ClubThreadShown.Whole, ClubLabels.shown(custom, "did:plc:alice"))
    }

    private fun <T> loaded(data: T) = ContentState(data, Origin.Network, LoadStatus.Idle)

    private val reports =
        persistentListOf(
            OpenReport("$discussion/${dave.value}/app.activitytracker.club.thread/3ksell", ReviewSubjectKind.Thread, now, 3, dave.value),
            OpenReport(dave.value, ReviewSubjectKind.Member, now, 2),
            OpenReport("$discussion/did:plc:x/app.example.thing/3k", ReviewSubjectKind.Other, now, 1),
        )

    private val detail = ReviewDetail(ReviewSubject.Thread(null, "Selling", null))

    private fun review(index: Int, detailLoaded: Boolean = true) =
        ClubReviewState(
            club.value,
            queue = loaded(reports),
            index = index,
            detail = if (detailLoaded) loaded(detail) else ContentState(null),
        )

    @Test
    fun theReviewIsDoneOnlyOnceTheQueueHasLoadedAndBeenStepppedThrough() {
        assertFalse(ClubReviewState(club.value).done, "not before the queue loads")
        assertTrue(ClubReviewState(club.value, queue = loaded(persistentListOf())).done, "nothing to review")
        assertFalse(review(2).done)
        assertTrue(review(3).done)
        assertNull(review(3).current)
    }

    @Test
    fun thePositionCountsFromOneAndGoesWhenDone() {
        assertEquals(ClubModerationTexts.position(1, 3), review(0).position)
        assertEquals(ClubModerationTexts.position(3, 3), review(2).position)
        assertNull(review(3).position)
        assertNull(ClubReviewState(club.value).position)
    }

    @Test
    fun answeringWaitsForTheDetailsAndForNothingOnItsWay() {
        assertTrue(review(0).canAnswer)
        assertFalse(review(0, detailLoaded = false).canAnswer)
        assertFalse(review(0).copy(answering = true).canAnswer)
        assertFalse(review(0).copy(canReview = false).canAnswer)
        assertFalse(review(3).canAnswer)
    }

    @Test
    fun memberActionsNeedSomeoneAndLabelsAreNotOfferedForAMember() {
        assertTrue(review(0).offersMemberActions, "a thread's author")
        assertTrue(review(0).offersLabels)
        assertTrue(review(1).offersMemberActions, "the member themselves")
        assertFalse(review(1).offersLabels)
        assertFalse(review(2).offersMemberActions, "no author known")
        assertTrue(review(2).offersLabels)
        assertFalse(review(3).offersMemberActions)
    }

    @Test
    fun theChosenRuleAndTheCurrentReportAreAskedOneByOne() {
        val rule = ClubRuleView("at:space/x/r2", title = "No selling", text = "")
        val state = review(0).copy(confirming = ReviewConfirm(ReviewAnswer.TAKE_DOWN, rule.uri))
        assertTrue(state.isChosenRule(rule))
        assertFalse(state.isChosenRule(rule.copy(uri = "at:space/x/r1")))
        assertTrue(state.isCurrent(reports[0]))
        assertFalse(state.isCurrent(reports[1]))
    }

    @Test
    fun bannedIsAStatusBadgeNotAnAlert() {
        assertEquals(StatusKind.Banned, ClubModerationTexts.bannedBadge.kind)
        assertEquals(AppText.named("club_banned_badge"), ClubModerationTexts.bannedBadge.text)
        assertFalse(ClubModerationTexts.bannedBadge.alert)
    }
}
