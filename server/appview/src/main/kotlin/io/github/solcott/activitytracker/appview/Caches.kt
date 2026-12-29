package io.github.solcott.activitytracker.appview

import com.github.benmanes.caffeine.cache.AsyncCache
import com.github.benmanes.caffeine.cache.Cache
import com.github.benmanes.caffeine.cache.Caffeine
import com.github.benmanes.caffeine.cache.Ticker
import java.util.concurrent.CompletableFuture
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.toJavaDuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.future.asDeferred
import kotlinx.coroutines.future.future

/**
 * A cache of at most [maxSize] entries (the least useful go first), each kept for [ttl] after it's written when one is given. It's timed by
 * the system's monotonic clock, so a step of the wall clock can't stretch or cut a TTL, unless a test passes its own [clock] to move time.
 * Eviction runs on the calling thread, so the cache is within its bound whenever a call returns. With [weakKeys], keys are compared by
 * identity and an entry goes once nothing else holds its key, as for one kept per `Database`.
 */
internal fun <K : Any, V : Any> boundedCache(
    maxSize: Long,
    ttl: Duration? = null,
    clock: Clock = Clock.System,
    weakKeys: Boolean = false,
): Cache<K, V> = builder(maxSize, ttl, clock).apply { if (weakKeys) weakKeys() }.build()

/**
 * [boundedCache]'s bounds for values that are fetched: it holds each value's future, so callers asking for one being fetched share that
 * fetch, a failed one is never kept, and [ttl] counts from when it finishes. Dropping a key while its fetch runs keeps the result out.
 */
internal fun <K : Any, V : Any> boundedAsyncCache(maxSize: Long, ttl: Duration? = null, clock: Clock = Clock.System): AsyncCache<K, V> =
    builder(maxSize, ttl, clock).buildAsync()

/**
 * A cache that only shares fetches under way: callers asking for a key being fetched await that fetch ([getOrFetch]), and its result is
 * gone once it finishes, for values whose holding and failures are kept elsewhere.
 */
internal fun <K : Any, V : Any> singleFlight(): AsyncCache<K, V> = boundedAsyncCache(maxSize = Long.MAX_VALUE, ttl = Duration.ZERO)

/**
 * [key]'s value, fetched by [load] when it isn't held or being fetched. The fetch runs in a job of its own on the caller's dispatcher, so a
 * caller that gives up doesn't cancel it for the others waiting on it (they await it through `asDeferred`, which never cancels the future).
 */
internal suspend fun <K : Any, V : Any> AsyncCache<K, V>.getOrFetch(key: K, load: suspend (K) -> V): V =
    checkNotNull(getOrFetchNullable(key, load))

/** [getOrFetch] for a [load] that may have nothing: its callers all get null, and nothing is kept, so the next call loads again. */
internal suspend fun <K : Any, V : Any> AsyncCache<K, V>.getOrFetchNullable(key: K, load: suspend (K) -> V?): V? {
    val context = currentCoroutineContext()
    // Caffeine drops an entry whose future completes with null, which its Java signature doesn't say it may.
    @Suppress("UNCHECKED_CAST")
    return get(key) { k, _ -> CoroutineScope(context.minusKey(Job)).future { load(k) } as CompletableFuture<V> }.asDeferred().await()
}

/** The bounds [boundedCache] and [boundedAsyncCache] share, for each to build. */
private fun builder(maxSize: Long, ttl: Duration?, clock: Clock): Caffeine<Any, Any> =
    Caffeine.newBuilder()
        .maximumSize(maxSize)
        .apply { if (ttl != null) expireAfterWrite(ttl.toJavaDuration()) }
        .ticker(if (clock == Clock.System) Ticker.systemTicker() else clock.ticker())
        .executor(Runnable::run)

/** [clock] as Caffeine reads time: nanoseconds, here from the epoch. */
internal fun Clock.ticker(): Ticker = Ticker { now().toEpochMilliseconds() * NANOS_PER_MILLI }

private const val NANOS_PER_MILLI = 1_000_000L
