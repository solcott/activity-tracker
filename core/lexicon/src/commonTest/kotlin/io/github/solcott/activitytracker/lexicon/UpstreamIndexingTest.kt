package io.github.solcott.activitytracker.lexicon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The upstream collections the AppView indexes from the firehose: [Nsid.indexedCollections] is its Jetstream filter (JetstreamConsumer).
 */
class UpstreamIndexingTest {
    @Test
    fun sharedActivitiesAreIndexedFromTheFirehose() {
        assertEquals("space.for-my.activity", Nsid.FORMY_ACTIVITY)
        assertTrue(Nsid.FORMY_ACTIVITY in Nsid.indexedCollections)
    }

    @Test
    fun outsideVerificationsAreIndexedFromTheFirehose() {
        assertTrue(Nsid.BSKY_GRAPH_VERIFICATION in Nsid.indexedCollections)
    }

    @Test
    fun aiPreferencesAreIndexedFromTheFirehose() {
        assertEquals("community.lexicon.preference.ai", Nsid.AI_PREFERENCE)
        assertTrue(Nsid.AI_PREFERENCE in Nsid.indexedCollections)
    }
}
