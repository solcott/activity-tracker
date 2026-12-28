package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.PoolLengths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PoolLengthsTest {
    @Test
    fun aYardPoolIsAWholeNumberOfYardsAndNotOfMeters() {
        assertEquals(25, PoolLengths.wholeYards(2_286))
        assertEquals(25, PoolLengths.wholeYards(2_287))
        for (meters in listOf(2_500, 3_200, 3_333, 5_000, 1, 0)) assertNull(PoolLengths.wholeYards(meters), "$meters cm")
    }

    @Test
    fun aMeterPoolIsTheNearestWholeMeter() {
        assertEquals(32, PoolLengths.wholeMeters(3_200))
        assertEquals(33, PoolLengths.wholeMeters(3_333))
    }
}
