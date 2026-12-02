package io.github.solcott.activitytracker.app.search

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.people.RowFollowEvent
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Search's people (graph/people-lists, graph/recent-searches): Recent before typing, results under You follow and Others, Follow in a row.
 */
@OptIn(ExperimentalTestApi::class)
class AthleteSearchUiTest {
    @Test
    fun recentSearchesShowBeforeTypingWithClearAndRemove() = runComposeUiTest {
        val events = mutableListOf<AthleteSearchEvent>()
        setContent { AppPreview { AthleteSearchUi(AthleteSearchSamples.recent.copy(eventSink = { events += it })) } }
        onNodeWithText("Recent").assertExists()
        onNodeWithText("Find athletes who use this app by name, @handle or DID.").assertDoesNotExist()
        onNodeWithText("Clear").performClick()
        assertEquals(AthleteSearchEvent.ClearRecent, events.last())
        onNodeWithContentDescription("Remove Bob from recent searches").performClick()
        assertEquals(AthleteSearchEvent.RemoveRecent(People.mutual.did), events.last())
        onNodeWithText("Bob").performClick()
        assertEquals(AthleteSearchEvent.Open(People.mutual.did), events.last())
    }

    @Test
    fun noRecentSearchesShowsThePrompt() = runComposeUiTest {
        setContent { AppPreview { AthleteSearchUi(AthleteSearchSamples.blank) } }
        onNodeWithText("Find athletes who use this app by name, @handle or DID.").assertExists()
        onNodeWithText("Recent").assertDoesNotExist()
    }

    @Test
    fun resultsAreSectionedAndFollowFromTheRow() = runComposeUiTest {
        val follows = mutableListOf<RowFollowEvent>()
        val loaded = AthleteSearchSamples.all.getValue(SampleKind.END)
        setContent { AppPreview { AthleteSearchUi(loaded.copy(follows = loaded.follows.copy(eventSink = { follows += it }))) } }
        onNodeWithText("You follow (2)").assertExists()
        onNodeWithText("Others (3)").assertExists()
        onNodeWithText("Ride\u00a0· 2 days ago\u00a0· 42\u00a0km").assertExists()
        onAllNodesWithText("Follow").onFirst().performClick()
        assertEquals(RowFollowEvent.Toggle(People.stranger), follows.single())
    }

    @Test
    fun aQueryNothingMatchedSaysSo() = runComposeUiTest {
        setContent { AppPreview { AthleteSearchUi(AthleteSearchSamples.variants.getValue("noMatch")) } }
        onNodeWithText("No athletes match", substring = true).assertExists()
    }
}
