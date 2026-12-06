package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.isNoWiderThan
import io.github.solcott.activitytracker.lexicon.app.rank
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * [Visibility.all] is generated in the lexicon's order, and [rank] reads that order as widest first. A reorder of `actor.defs#visibility`'s
 * known values would silently change who each tier admits, so the order is pinned here.
 */
class VisibilityOrderTest {
    @Test
    fun visibilitiesRunWidestFirst() {
        assertEquals(listOf("public", "followers", "mutuals", "self"), Visibility.all)
        assertEquals(listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.MUTUALS, Visibility.SELF), Visibility.all)
    }

    @Test
    fun anUnknownValueRanksAsSelf() {
        assertEquals(Visibility.rank(Visibility.SELF), Visibility.rank("friends"))
        assertTrue(Visibility.isNoWiderThan("friends", Visibility.MUTUALS))
    }
}
