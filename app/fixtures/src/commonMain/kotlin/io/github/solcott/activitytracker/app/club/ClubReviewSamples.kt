package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.data.clubs.ReviewAnswer
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.atgrp.ModReasonType
import io.github.solcott.activitytracker.lexicon.atproto.LabelValue
import io.github.solcott.dataresult.DataError
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

// A club's review (clubs/club-moderation): Lone Peak Riders' open reports, as Ana, one of its moderators, steps through them.

object ClubReviewSamples {
    private const val CLUB = "did:plc:lonepeak"
    private const val DISCUSSION = "at:space/did:plc:lonepeak/app.activitytracker.space.clubDiscussion/self"

    private val dave = Did("did:plc:dave")

    /** Dave's thread selling a bike, reported first 40 minutes ago; Bob's comment; an event; and Dave himself. */
    val reports: ImmutableList<OpenReport>
        get() =
            persistentListOf(
                OpenReport(
                    "$DISCUSSION/${dave.value}/app.activitytracker.club.thread/3ksell",
                    ReviewSubjectKind.Thread,
                    Fixed.NOW - 40.minutes,
                    reportCount = 3,
                    author = dave.value,
                ),
                OpenReport(
                    "$DISCUSSION/${Fixed.BOB.value}/app.activitytracker.club.comment/3kc1",
                    ReviewSubjectKind.Comment,
                    Fixed.NOW - 2.hours,
                    reportCount = 1,
                    author = Fixed.BOB.value,
                ),
                OpenReport(
                    "at:space/$CLUB/community.lexicon.calendar.collection/self/${dave.value}/community.lexicon.calendar.event/3kev",
                    ReviewSubjectKind.Event,
                    Fixed.NOW - 5.hours,
                    reportCount = 1,
                    author = dave.value,
                ),
                OpenReport(dave.value, ReviewSubjectKind.Member, Fixed.NOW - 1.days, reportCount = 2),
            )

    val rules: ImmutableList<ClubRuleView>
        get() =
            persistentListOf(
                ClubRuleView("at:space/$CLUB/org.atgrp.members/self/r1", title = "No drop", text = "We regroup at every junction."),
                ClubRuleView("at:space/$CLUB/org.atgrp.members/self/r2", title = "No selling", text = "Classifieds go in the swap thread."),
            )

    /** The thread reopened by Dave's appeal of its takedown. */
    private val appealedDetail: ReviewDetail
        get() =
            threadDetail.copy(
                appeal = ReviewAppeal(Fixed.NOW - 5.minutes, "It's a club member selling to members, not spam.", LabelValue.TAKEDOWN),
            )

    private val threadDetail: ReviewDetail
        get() =
            ReviewDetail(
                subject =
                    ReviewSubject.Thread(
                        fakeProfileBasic(dave, displayName = "Dave"),
                        "Selling my Stumpjumper, DM me",
                        "Barely ridden, $2,400 or best offer. Can meet at the trailhead Saturday.",
                    ),
                reasons = persistentListOf(ReviewReason(ModReasonType.VIOLATION, 2), ReviewReason(ModReasonType.SPAM, 1)),
                notes =
                    persistentListOf(
                        ReviewNote("Third sale post this month.", Fixed.NOW - 40.minutes),
                        ReviewNote("There's a swap thread for this.", Fixed.NOW - 20.minutes),
                    ),
                citedRule = "No selling",
            )

    private val withHistory: ReviewDetail
        get() =
            threadDetail.copy(
                history =
                    persistentListOf(
                        ReviewHistoryEntry(ReviewOutcome.Kept, reports = 1, at = Fixed.NOW - 5.days),
                        ReviewHistoryEntry(ReviewOutcome.Hidden, reports = 2, at = Fixed.NOW - 12.days),
                    ),
            )

    private val details: Map<ReviewSubjectKind, ReviewDetail>
        get() =
            mapOf(
                ReviewSubjectKind.Thread to threadDetail,
                ReviewSubjectKind.Comment to
                    ReviewDetail(
                        ReviewSubject.Comment(
                            fakeProfileBasic(Fixed.BOB),
                            "Ride slower then, nobody's waiting for you.",
                            "Saturday dawn patrol?",
                        ),
                        reasons = persistentListOf(ReviewReason(ModReasonType.RUDE, 1)),
                    ),
                ReviewSubjectKind.Event to
                    ReviewDetail(
                        ReviewSubject.Event("Bike swap meet", Fixed.NOW + 2.days, "Corner Canyon trailhead"),
                        reasons = persistentListOf(ReviewReason(ModReasonType.MISLEADING, 1)),
                    ),
                ReviewSubjectKind.Member to
                    ReviewDetail(
                        ReviewSubject.Member(fakeProfileBasic(dave, displayName = "Dave"), dave.value),
                        reasons = persistentListOf(ReviewReason(ModReasonType.SPAM, 2)),
                    ),
            )

    /** The review on its [index]th report, its details loaded. */
    fun at(index: Int, detail: ReviewDetail? = details[reports[index].kind]) =
        ClubReviewState(
            CLUB,
            clubName = "Lone Peak Riders",
            queue = ContentStates.loaded(reports),
            index = index,
            detail = ContentStates.loaded(detail),
            rules = rules,
        )

    /** The queue's content-loading states, on the first report. */
    val all: Map<String, ClubReviewState>
        get() =
            contentSamples(persistentListOf(), reports) { queue ->
                at(0)
                    .copy(
                        queue = queue,
                        detail = if (queue.data.isEmpty()) ContentStates.loading(null) else ContentStates.loaded(threadDetail),
                    )
            } + mapOf(SampleKind.EMPTY to at(0).copy(queue = ContentStates.loaded(persistentListOf()), detail = ContentStates.loaded(null)))

    /**
     * What [all] doesn't show: a comment, an event and a member under review; earlier answers, open; the reporters' notes; each
     * confirmation; an author's appeal; reports answered in this pass, marked in the side pane; the last report; All reviewed; the report's
     * details failing; an answer failing; and no session as the club.
     */
    val variants: Map<String, ClubReviewState>
        get() =
            mapOf(
                "comment" to at(1),
                "event" to at(2),
                "member" to at(3),
                "history" to at(0, withHistory),
                "historyOpen" to at(0, withHistory).copy(historyOpen = true),
                "notes" to at(0).copy(notesOpen = true),
                "confirmTakeDown" to at(0).copy(confirming = ReviewConfirm(ReviewAnswer.TAKE_DOWN, rules[1].uri)),
                "confirmRemove" to at(3).copy(confirming = ReviewConfirm(ReviewAnswer.REMOVE)),
                "confirmBan" to at(3).copy(confirming = ReviewConfirm(ReviewAnswer.BAN)),
                "last" to at(3).copy(answered = 2, skipped = 1),
                "done" to at(0).copy(index = reports.size, detail = ContentStates.loaded(null), answered = 3, skipped = 1),
                "detailFailed" to at(0).copy(detail = ContentStates.failed(null)),
                "answerFailed" to at(0).copy(error = UiError(UiError.Kind.AnswerClubReport, DataError.Network)),
                "answering" to at(0).copy(answering = true),
                "signIn" to at(0).copy(canReview = false),
                "appealed" to at(0, appealedDetail),
                "confirmReverse" to at(0, appealedDetail).copy(confirming = ReviewConfirm(ReviewAnswer.REVERSE)),
                "answeredPane" to at(2).copy(answered = 2, answeredSubjects = reports.take(2).map { it.subject }.toImmutableList()),
                "single" to at(0).copy(queue = ContentStates.loaded(reports.take(1).toImmutableList())),
            )
}
