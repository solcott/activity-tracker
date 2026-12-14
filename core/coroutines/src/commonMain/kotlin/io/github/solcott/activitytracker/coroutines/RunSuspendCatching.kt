package io.github.solcott.activitytracker.coroutines

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract
import kotlin.coroutines.cancellation.CancellationException

/** Like [runCatching], but rethrows [CancellationException] so callers in coroutines stay cancellable. */
@Suppress("TooGenericExceptionCaught")
inline fun <R> runSuspendCatching(block: () -> R): Result<R> = runCatching(block).throwIf { it is CancellationException }

/** Receiver form of [runSuspendCatching], mirroring [kotlin.runCatching]. */
@Suppress("TooGenericExceptionCaught")
inline fun <T, R> T.runSuspendCatching(block: T.() -> R): Result<R> = runCatching(block).throwIf { it is CancellationException }

/** Rethrows this failure if [predicate] holds, returning this [Result] otherwise. */
@OptIn(ExperimentalContracts::class)
inline fun <V> Result<V>.throwIf(predicate: (Throwable) -> Boolean): Result<V> {
    contract { callsInPlace(predicate, InvocationKind.AT_MOST_ONCE) }
    val error = this.exceptionOrNull()
    return when {
        error != null && predicate(error) -> throw error
        else -> this
    }
}
