package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.clubs.ReviewAnswer
import io.github.solcott.activitytracker.lexicon.atgrp.ALL
import io.github.solcott.activitytracker.lexicon.atgrp.ModReasonType
import io.github.solcott.activitytracker.lexicon.atproto.LabelValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/** The review, and what club moderation leaves in the club: the placeholder, the collapse, the notice and the rules sheet. */
@OptIn(ExperimentalTestApi::class)
class ClubModerationUiTest {
    private fun show(content: @Composable () -> Unit, checks: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { AppPreview { content() } }
        checks()
    }

    @Test
    fun theReviewShowsTheReportItsReasonsAndAnswers() {
        val events = mutableListOf<ClubReviewEvent>()
        val state = ClubReviewSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        show({ ClubReviewUi(state) }) {
            onNodeWithText("1 of 4").assertExists()
            onNodeWithText("Selling my Stumpjumper, DM me").assertExists()
            onNodeWithText("Keep").performClick()
            onNodeWithText("Take down").performClick()
            onNodeWithText("Skip").performClick()
        }
        assertEquals(
            listOf(
                ClubReviewEvent.Answer(ReviewAnswer.KEEP),
                ClubReviewEvent.Answer(ReviewAnswer.TAKE_DOWN),
                ClubReviewEvent.Skip,
            ),
            events,
        )
    }

    @Test
    fun aMemberIsAnsweredOnlyWithKeepRemoveOrBan() {
        show({ ClubReviewUi(ClubReviewSamples.variants.getValue("member")) }) {
            onNodeWithText("Keep").assertExists()
            onNodeWithText("Hide").assertDoesNotExist()
            onNodeWithContentDescription("More answers").assertExists()
        }
    }

    @Test
    fun answeringHoldsTheBar() {
        show({ ClubReviewUi(ClubReviewSamples.variants.getValue("answering")) }) { onNodeWithText("Keep").assertIsNotEnabled() }
    }

    @Test
    fun afterTheLastReportItSaysAllReviewed() {
        show({ ClubReviewUi(ClubReviewSamples.variants.getValue("done")) }) {
            onNodeWithText("All reviewed").assertExists()
            onNodeWithText("Keep").assertDoesNotExist()
        }
    }

    @Test
    fun aTakenDownThreadIsAPlaceholderAndAHiddenOneCollapses() {
        val events = mutableListOf<ClubEvent>()
        val state = ClubDiscussionSamples.variants.getValue("moderated").copy(eventSink = { events += it })
        show({ ClubUi(state) }) {
            onNodeWithText("Taken down by Lone Peak Riders").assertExists()
            onNodeWithText("Hidden by the club's moderators").assertExists()
            onNodeWithText("Show").performClick()
        }
        assertTrue(events.single() is ClubEvent.OpenThread)
    }

    @Test
    fun theAuthorSeesTheNoticeAndAppeals() {
        val events = mutableListOf<ClubThreadEvent>()
        val state = ClubThreadSamples.variants.getValue("takenDownOwn").copy(eventSink = { events += it })
        show({ ClubThreadUi(state) }) {
            onNodeWithText("Your thread was taken down").assertExists()
            onNodeWithText("Appeal").performClick()
        }
        assertEquals(listOf<ClubThreadEvent>(ClubThreadEvent.Appeal), events)
    }

    @Test
    fun joiningAClubWithRulesAsksToAgree() {
        val events = mutableListOf<ClubEvent>()
        val state = ClubSamples.variants.getValue("rulesSheet").copy(eventSink = { events += it })
        show({ ClubUi(state) }) { onNodeWithText("Agree and join").performClick() }
        assertTrue(ClubEvent.AgreeAndJoin in events)
    }

    /** What answering an appeal says: Keep per label, the reversed notice, and each outcome's history line. */
    private fun reversalTexts(zone: TimeZone): List<AppText> =
        listOf(LabelValue.TAKEDOWN, LabelValue.HIDE, null).map(ClubModerationTexts::keep) +
            ModerationNotice(LabelValue.TAKEDOWN, appeal = AppealState.Reversed).let {
                listOf(ClubModerationTexts.noticeTitle(it), ClubModerationTexts.noticeBody(it))
            } +
            ReviewOutcome.entries.map {
                ClubModerationTexts.historyLine(ReviewHistoryEntry(it, 1, Instant.parse("2026-12-01T12:00:00Z")), zone)
            }

    @Test
    fun everyNameClubModerationChoosesHasItsString() {
        val review = ClubReviewSamples.variants.values + ClubReviewSamples.all.values
        val zone = TimeZone.UTC
        val texts =
            review.flatMap { state ->
                listOfNotNull(
                    state.position,
                    state.current?.let { ClubModerationTexts.reportedIn(state.clubName, it.firstReportedAt, it.firstReportedAt) },
                    state.shownDetail?.let { ClubModerationTexts.reasonsSpoken(it.reasons) },
                    state.shownDetail?.let { ClubModerationTexts.historySummary(it.history, zone) },
                    state.confirming?.let { ClubModerationTexts.confirmTitle(it, ReviewSubjectKind.Thread, "Dave") },
                    state.confirming?.let { ClubModerationTexts.confirmMessage(it, "No selling") },
                    state.confirming?.let { ClubModerationTexts.confirmMessage(it, null) },
                )
            } +
                ReviewAnswer.entries.map(ClubModerationTexts::answer) +
                ReviewSubjectKind.entries.map(ClubModerationTexts::unavailable) +
                ReviewSubjectKind.entries.map(ClubModerationTexts::kindLabel) +
                ModReasonType.ALL.map(ClubModerationTexts::reason) +
                appealTexts +
                AppealState.entries.mapNotNull(ClubModerationTexts::appealState) +
                reversalTexts(zone) +
                listOf(LabelValue.TAKEDOWN, LabelValue.HIDE).flatMap {
                    val notice = ModerationNotice(it, rule = "No selling", reasonType = ModReasonType.SPAM)
                    listOf(ClubModerationTexts.noticeTitle(notice), ClubModerationTexts.noticeBody(notice))
                } +
                listOf(
                    ClubModerationTexts.toReview(3),
                    ClubModerationTexts.toReviewLabel(3),
                    ClubModerationTexts.review,
                    ClubModerationTexts.reviewTitle,
                    ClubModerationTexts.inboxSection,
                    ClubModerationTexts.notes(2),
                    ClubModerationTexts.cited("No selling"),
                    ClubModerationTexts.skip,
                    ClubModerationTexts.more,
                    ClubModerationTexts.whichRule,
                    ClubModerationTexts.noRule,
                    ClubModerationTexts.numberedRule(1, "No drop"),
                    ClubModerationTexts.allReviewed,
                    ClubModerationTexts.doneSummary(3, 0),
                    ClubModerationTexts.doneSummary(3, 1),
                    ClubModerationTexts.takenDownBy("Lone Peak Riders"),
                    ClubModerationTexts.hidden,
                    ClubModerationTexts.show,
                    ClubModerationTexts.appeal,
                    ClubModerationTexts.appealTitle,
                    ClubModerationTexts.appealNote,
                    ClubModerationTexts.appealSend,
                    ClubModerationTexts.rulesTitle,
                    ClubModerationTexts.rulesIntro("Lone Peak Riders"),
                    ClubModerationTexts.agreeAndJoin,
                    ClubModerationTexts.agreeAndRequest,
                    ClubModerationTexts.banned,
                    ClubModerationTexts.bannedBadge.text,
                )
        val known = Res.allStringResources.keys + Res.allPluralStringResources.keys
        val missing = texts.flatMap(::names).distinct().filterNot { it in known }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    /** The review's appeal marker and the side pane's Answered line. */
    private val appealTexts: List<AppText>
        get() {
            val appeal = ReviewAppeal(Instant.fromEpochSeconds(0), "Not spam")
            return listOfNotNull(
                ClubModerationTexts.answeredRow,
                ClubModerationTexts.appealed(appeal, Instant.fromEpochSeconds(300)),
                ClubModerationTexts.appealQuote(appeal),
            )
        }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
