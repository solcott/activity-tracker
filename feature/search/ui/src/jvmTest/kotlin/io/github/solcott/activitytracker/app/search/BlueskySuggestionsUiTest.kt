package io.github.solcott.activitytracker.app.search

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.people.BlueskyGlimpseEvent
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** People you follow on Bluesky (graph/bluesky-suggestions): the See all page, and Search's section after Recent. */
@OptIn(ExperimentalTestApi::class)
class BlueskySuggestionsUiTest {
    @Test
    fun seeAllListsThemUnderItsTitle() = runComposeUiTest {
        val events = mutableListOf<BlueskySuggestionsEvent>()
        setContent {
            AppPreview {
                BlueskySuggestionsUi(BlueskySuggestionsSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it }))
            }
        }
        onNodeWithText("People you follow on Bluesky").assertExists()
        onNodeWithText("Fay").performClick()
        assertEquals(
            BlueskySuggestionsEvent.Open(BlueskySuggestionsSamples.suggestions.first().did),
            events.filterIsInstance<BlueskySuggestionsEvent.Open>().single(),
        )
    }

    @Test
    fun anEmptyListSaysNoOneUsesTheAppYet() = runComposeUiTest {
        setContent { AppPreview { BlueskySuggestionsUi(BlueskySuggestionsSamples.all.getValue(SampleKind.EMPTY)) } }
        onNodeWithText("None of the people you follow on Bluesky use this app yet.").assertExists()
    }

    @Test
    fun searchShowsThemAfterRecentWithSeeAllAndDismiss() = runComposeUiTest {
        val events = mutableListOf<BlueskyGlimpseEvent>()
        val state = AthleteSearchSamples.variants.getValue("bluesky")
        setContent { AppPreview { AthleteSearchUi(state.copy(bluesky = state.bluesky.copy(eventSink = { events += it }))) } }
        onNodeWithText("People you follow on Bluesky").assertExists()
        onNode(hasText("See all") and hasClickAction()).performClick()
        onNode(hasText("Dismiss") and hasClickAction()).performClick()
        assertEquals(listOf(BlueskyGlimpseEvent.SeeAll, BlueskyGlimpseEvent.Dismiss), events)
    }
}
