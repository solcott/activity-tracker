package io.github.solcott.activitytracker.appview

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield

class CachesTest {
    @Test
    fun aFullCacheDropsEntriesInsteadOfGrowingOrStartingOver() {
        val cache = boundedCache<Int, String>(maxSize = 100)
        repeat(1_000) { cache.put(it, "v$it") }
        cache.cleanUp()

        assertTrue(cache.estimatedSize() <= 100, "size ${cache.estimatedSize()}")
        assertTrue(cache.estimatedSize() > 0, "it keeps entries rather than clearing")
    }

    @Test
    fun entriesExpireByTheGivenClock() {
        val clock = MutableClock(Instant.fromEpochSeconds(1_700_000_000))
        val cache = boundedCache<String, String>(maxSize = 10, ttl = 10.minutes, clock = clock)
        cache.put("did:plc:alice", "key")

        clock.now += 9.minutes
        assertEquals("key", cache.getIfPresent("did:plc:alice"))
        clock.now += 2.minutes
        assertNull(cache.getIfPresent("did:plc:alice"))
    }

    @Test
    fun aSingleFlightSharesAFetchUnderWayAndKeepsNothingAfter() = runBlocking {
        val fetching = singleFlight<String, String>()
        val gate = CompletableDeferred<Unit>()
        var loads = 0
        val load: suspend (String) -> String? = {
            loads++
            gate.await()
            "data"
        }

        val first = async(start = CoroutineStart.UNDISPATCHED) { fetching.getOrFetchNullable("cid", load) }
        val second = async(start = CoroutineStart.UNDISPATCHED) { fetching.getOrFetchNullable("cid", load) }
        yield()
        // The first caller leaving doesn't cancel the fetch the second waits on.
        first.cancelAndJoin()
        gate.complete(Unit)
        assertEquals("data", second.await())
        assertEquals(1, loads)

        assertEquals("data", fetching.getOrFetchNullable("cid", load))
        assertEquals(2, loads, "nothing is held once a fetch ends")
    }

    @Test
    fun aFetchThatFindsNothingIsNotKept() = runBlocking {
        val cache = boundedAsyncCache<String, String>(maxSize = 10)
        var loads = 0
        val load: suspend (String) -> String? = { if (++loads == 1) null else "data" }

        assertNull(cache.getOrFetchNullable("cid", load))
        assertEquals("data", cache.getOrFetchNullable("cid", load))
        assertEquals("data", cache.getOrFetchNullable("cid", load))
        assertEquals(2, loads)
    }
}
