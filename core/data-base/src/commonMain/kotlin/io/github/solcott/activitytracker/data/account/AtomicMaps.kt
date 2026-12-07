package io.github.solcott.activitytracker.data.account

import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/** [key]'s value in this app-wide map, or [create]'s, added, when it has none; concurrent callers all get the one added. */
@OptIn(ExperimentalAtomicApi::class)
fun <K, V> AtomicReference<Map<K, V>>.getOrPut(key: K, create: () -> V): V {
    while (true) {
        val current = load()
        current[key]?.let {
            return it
        }
        val created = create()
        if (compareAndSet(current, current + (key to created))) return created
    }
}
