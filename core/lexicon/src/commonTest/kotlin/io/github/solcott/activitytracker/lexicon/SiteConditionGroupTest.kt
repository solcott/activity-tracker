package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteConditionGroup
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Which group each condition tag answers and which a site kind keeps (sites/crags, sites/water-spots). */
class SiteConditionGroupTest {
    @Test
    fun everyKnownTagHasOneGroup() {
        SiteCondition.all.forEach { tag -> assertEquals(1, SiteConditionGroup.entries.count { tag in it.tags }, tag) }
        assertNull(SiteConditionGroup.of("icy"))
        assertEquals(SiteConditionGroup.SIZE, SiteConditionGroup.of(SiteCondition.HEAD_HIGH))
    }

    @Test
    fun aSurfSpotKeepsTheFirstOfEachSingleChoiceGroupAndEveryHazard() {
        val tags = listOf(SiteCondition.WAIST_CHEST, SiteCondition.OVERHEAD, SiteCondition.ALGAE, SiteCondition.CURRENT, SiteCondition.DAMP)
        assertEquals(
            listOf(SiteCondition.WAIST_CHEST, SiteCondition.CURRENT, SiteCondition.ALGAE),
            SiteConditionGroup.keep(SiteKind.SURF, tags),
        )
    }

    @Test
    fun aSwimSpotKeepsSurfaceAndHazardsAlone() {
        assertEquals(
            listOf(SiteCondition.ALGAE),
            SiteConditionGroup.keep(SiteKind.SWIM, listOf(SiteCondition.HEAD_HIGH, SiteCondition.ALGAE, SiteCondition.GUSTY)),
        )
    }

    @Test
    fun aCragKeepsOnlyItsOwnTags() {
        assertEquals(
            listOf(SiteCondition.DAMP, SiteCondition.SEEPING),
            SiteConditionGroup.keep(SiteKind.CRAG, listOf(SiteCondition.SEEPING, SiteCondition.CLEAN, SiteCondition.DAMP)),
        )
        assertEquals(emptyList(), SiteConditionGroup.keep(SiteKind.DIVE, listOf(SiteCondition.DRY)))
    }
}
