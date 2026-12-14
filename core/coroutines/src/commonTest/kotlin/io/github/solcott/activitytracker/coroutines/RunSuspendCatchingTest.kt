package io.github.solcott.activitytracker.coroutines

import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

class RunSuspendCatchingTest {
    @Test fun successReturnsValue() = runTest { assertEquals(42, runSuspendCatching { 42 }.getOrThrow()) }

    @Test
    fun exceptionBecomesFailure() = runTest {
        val result = runSuspendCatching { error("boom") }
        assertIs<IllegalStateException>(result.exceptionOrNull())
    }

    @Test
    fun cancellationExceptionIsRethrown() = runTest {
        assertFailsWith<CancellationException> { runSuspendCatching { throw CancellationException("cancelled") } }
    }

    @Test
    fun cancellingJobDoesNotProduceFailure() = runTest {
        val started = CompletableDeferred<Unit>()
        var result: Result<Unit>? = null
        val job = launch {
            result = runSuspendCatching {
                started.complete(Unit)
                awaitCancellation()
            }
        }
        started.await()
        job.cancel()
        job.join()
        assertTrue(job.isCancelled)
        assertNull(result)
    }

    @Test
    fun receiverFormReturnsValueAndCatchesExceptions() = runTest {
        assertEquals(6, "hello!".runSuspendCatching { length }.getOrThrow())
        val failure = "hello".runSuspendCatching { error("boom") }
        assertIs<IllegalStateException>(failure.exceptionOrNull())
    }

    @Test
    fun receiverFormRethrowsCancellation() = runTest {
        assertFailsWith<CancellationException> { "hello".runSuspendCatching { throw CancellationException("cancelled") } }
    }

    @Test
    fun throwIfRethrowsMatchingFailureAndKeepsOthers() {
        assertFailsWith<IllegalArgumentException> {
            runSuspendCatching { throw IllegalArgumentException("bad") }.throwIf { it is IllegalArgumentException }
        }
        val kept = runSuspendCatching { error("boom") }.throwIf { it is IllegalArgumentException }
        assertIs<IllegalStateException>(kept.exceptionOrNull())
    }

    @Test
    fun throwIfDoesNotInvokePredicateOnSuccess() {
        var called = false
        val value = runSuspendCatching {
            7
        }
            .throwIf {
                called = true
                true
            }
        assertEquals(7, value.getOrThrow())
        assertFalse(called)
    }
}
