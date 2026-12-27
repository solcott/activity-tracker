package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.fakeEffort
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.PersonalMark
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.toImmutableList

/** An effort's marks (segments/segment-efforts): their words, order and look, on an activity's page and on the segment's own. */
@OptIn(ExperimentalTestApi::class)
class EffortMarksUiTest {
    /** Rattler ridden in 15:40, then 15:20, then 15:08, fastest first as the page lists them. */
    private val threeTimesFaster =
        listOf(
            fakeEffort(elapsed = 908, startedOn = "2026-05-31", best = true, rank = 2, mark = PersonalMark.PR, gainMs = 12_000),
            fakeEffort(elapsed = 920, startedOn = "2026-05-20", startOffset = 700, mark = PersonalMark.PR, gainMs = 20_000),
            fakeEffort(elapsed = 940, startedOn = "2026-05-10", startOffset = 800, mark = PersonalMark.FIRST_TIME),
        )

    private fun gain(ms: Int, track: Boolean = false): EffortMark? {
        val effort = if (track) checkNotNull(LapTrackSamples.cycleCircuit.efforts.first()).copy(rank = null) else fakeEffort()
        return EffortTexts.marks(effort.copy(personalMark = PersonalMark.PR, gainMs = ms)).getOrNull(1)
    }

    @Test
    fun aSegmentsPageTellsTheBestFromPastPrs() {
        val marks = threeTimesFaster.map(EffortTexts::marksOnSegment)
        assertEquals(listOf(EffortMarkKind.Solid, EffortMarkKind.Podium), marks[0].map { it.kind })
        assertEquals(AppText.named("segment_best"), marks[0].first().text)
        assertEquals(listOf(EffortMark(EffortMarkKind.Quiet, AppText.named("segment_pr"), AppText.named("segment_pr_spoken"))), marks[1])
        assertTrue(marks[2].isEmpty())
    }

    @Test
    fun theSegmentPageDrawsBestOnceAndThePastPrOnce() = runComposeUiTest {
        val state = SegmentSamples.loaded.copy(efforts = threeTimesFaster.toImmutableList())
        setContent { AppPreview { LazyColumn { efforts(state) } } }
        onAllNodesWithContentDescription("Best").assertCountEquals(1)
        onAllNodesWithContentDescription("Personal record").assertCountEquals(1)
        onAllNodesWithText("15:08").assertCountEquals(1)
    }

    @Test
    fun anActivitysMarksComeInOrderWithTheirKinds() {
        assertEquals(
            listOf(EffortMarkKind.Solid, EffortMarkKind.Muted, EffortMarkKind.Podium),
            EffortTexts.marks(threeTimesFaster[0]).map { it.kind },
        )
        // A first time carries no gain, whatever the AppView served.
        assertEquals(
            listOf(EffortMark(EffortMarkKind.Muted, AppText.named("segment_first_time"))),
            EffortTexts.marks(threeTimesFaster[2].copy(gainMs = 5)),
        )
        assertEquals(EffortMarkKind.Place, EffortTexts.marks(fakeEffort(rank = 5)).single().kind)
        assertTrue(EffortTexts.marks(fakeEffort(rank = 11)).isEmpty())
        // Nothing stands in for a mark an older AppView doesn't serve, and a newer one's unknown mark says nothing.
        assertTrue(EffortTexts.marks(fakeEffort(best = true)).isEmpty())
        assertTrue(EffortTexts.marks(fakeEffort(mark = "legend")).isEmpty())
    }

    @Test
    fun aGainReadsInSecondsThenMinutesAndToTheTenthOnATrack() {
        assertEquals(AppText.named("segment_gain_seconds", AppText.written("12")), gain(12_000)?.text)
        assertEquals(AppText.named("segment_gain", StatText.spokenDuration(12)), gain(12_000)?.spoken)
        assertEquals(AppText.named("segment_gain", AppText.written("1:05")), gain(65_000)?.text)
        assertEquals(AppText.named("segment_gain_seconds", AppText.written("1.4")), gain(1_400, track = true)?.text)
        assertEquals(AppText.named("segment_gain_seconds_spoken", AppText.written("1.4")), gain(1_400, track = true)?.spoken)
        assertEquals(AppText.named("segment_gain", AppText.written("1:05.2")), gain(65_200, track = true)?.text)
    }

    @Test
    fun everyMarkHasItsStrings() {
        val efforts: List<EffortView> =
            (PersonalMark.all.map { fakeEffort(mark = it, gainMs = 65_000, rank = 2) } + fakeEffort(mark = PersonalMark.PR, gainMs = 9_000))
        val marks =
            efforts.flatMap { EffortTexts.marks(it) + EffortTexts.marksOnSegment(it.copy(best = true)) } + listOfNotNull(gain(900, true))
        val names = marks.flatMap { names(it.text) + names(it.spoken) }.distinct()
        val missing = names.filterNot { it in Res.allStringResources || it in Res.allPluralStringResources || "ordinals" in it }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
