package io.github.solcott.activitytracker.app.divesite

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The radius range both UIs' sliders read from the state (dive-sites/site-creation), the lexicon's bounds on a site's radius. */
class CreateDiveSiteStateTest {
    @Test
    fun theRadiusRunsFromTheLexiconsMinimumToItsMaximum() {
        val state = CreateDiveSiteState()
        assertEquals(25, state.minRadius)
        assertEquals(500, state.maxRadius)
        assertTrue(state.radius in state.minRadius..state.maxRadius)
    }
}
