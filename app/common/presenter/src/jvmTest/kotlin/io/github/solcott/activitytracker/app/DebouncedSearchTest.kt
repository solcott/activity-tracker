package io.github.solcott.activitytracker.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.test.presenterTestOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class DebouncedSearchTest {
    private data class State(val answer: String?, val searching: Boolean) : CircuitUiState

    @Test
    fun keepsTheLastAnswerWhileTheNextIsAsked_andDropsItWithTheQuery() = runTest {
        var query by mutableStateOf<String?>("bea")
        val asked = mutableListOf<String>()
        presenterTestOf({
            val search =
                rememberDebouncedSearch(query) {
                    asked += it
                    "found $it"
                }
            State(search.answer, search.searching)
        }) {
            var state = awaitItem()
            while (state.answer != "found bea" || state.searching) state = awaitItem()

            query = "bear"
            do state = awaitItem() while (!state.searching)
            assertEquals("found bea", state.answer)
            while (state.answer != "found bear" || state.searching) state = awaitItem()

            query = null
            do state = awaitItem() while (state.answer != null)
            assertNull(state.answer)
            assertEquals(listOf("bea", "bear"), asked)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
